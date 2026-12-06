package com.droidstorage.app.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.BreadcrumbNode
import com.droidstorage.app.domain.model.CleanupRecommendation
import com.droidstorage.app.domain.model.DeletionRequest
import com.droidstorage.app.domain.model.ExplorerEntry
import com.droidstorage.app.domain.model.ExplorerLocation
import com.droidstorage.app.domain.model.HashVerificationMode
import com.droidstorage.app.domain.model.RiskLevel
import com.droidstorage.app.domain.model.SafFolderInfo
import com.droidstorage.app.domain.model.ScanSnapshot
import com.droidstorage.app.domain.model.ScanState
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.SmartSelectStrategy
import com.droidstorage.app.domain.model.SortDirection
import com.droidstorage.app.domain.model.SortOption
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.domain.model.StorageOverview
import com.droidstorage.app.domain.repository.StorageRepository
import com.droidstorage.app.domain.usecase.AnalyzeLargeFilesUseCase
import com.droidstorage.app.domain.usecase.LargeFileQuery
import com.droidstorage.app.navigation.DroidStorageRoute
import com.droidstorage.app.permissions.StoragePermissionState
import com.droidstorage.app.util.ByteFormatter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AnalyzerSubTab(val label: String) {
    LARGE_FILES("Large Files"),
    SAFE_CLEANUP("Safe Cleanup")
}

data class AnalyzerFilterState(
    val subTab: AnalyzerSubTab = AnalyzerSubTab.LARGE_FILES,
    val searchQuery: String = "",
    val selectedCategory: StorageCategory? = null,
    val minSizeOverrideBytes: Long? = null, // null = follow user AppSettings threshold
    val sortOption: SortOption = SortOption.SIZE,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val selectedUris: Set<String> = emptySet(),
    val expandedRecommendationId: String? = null
)

data class DuplicatesUiState(
    val searchQuery: String = "",
    val selectedCategory: StorageCategory? = null,
    val selectedUris: Set<String> = emptySet(),
    val expandedGroupHashes: Set<String> = emptySet()
)

data class ExplorerUiState(
    val location: ExplorerLocation = ExplorerLocation.Roots,
    val entries: List<ExplorerEntry> = emptyList(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.NAME,
    val sortDirection: SortDirection = SortDirection.ASCENDING,
    val categoryFilter: StorageCategory? = null,
    val selectedUris: Set<String> = emptySet(),
    val inspectedEntry: ExplorerEntry? = null,
    val inspectedSha256: String? = null,
    val isHashingInspected: Boolean = false
)

sealed interface UiEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : UiEvent
    data class OpenFile(val file: ScannedFile) : UiEvent
    data class LaunchSystemDelete(val uris: List<String>, val totalBytes: Long) : UiEvent
    data class NavigateTo(val route: DroidStorageRoute) : UiEvent
}

class MainViewModel(
    private val repository: StorageRepository,
    private val analyzeLargeFilesUseCase: AnalyzeLargeFilesUseCase = AnalyzeLargeFilesUseCase(),
    initialSdkInt: Int = 34
) : ViewModel() {

    val scanState: StateFlow<ScanState> = repository.scanState
    val latestSnapshot: StateFlow<ScanSnapshot?> = repository.latestSnapshot
    val grantedSafFolders: StateFlow<List<SafFolderInfo>> = repository.grantedSafFolders

    val settings: StateFlow<AppSettings> = repository.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = AppSettings()
    )

    private val _baseOverview = MutableStateFlow(StorageOverview.EMPTY)

    /** Live device overview combining scanned index stats with immediate StatFs capacity. */
    val storageOverview: StateFlow<StorageOverview> = combine(
        _baseOverview,
        latestSnapshot
    ) { base, snapshot ->
        snapshot?.overview ?: base
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = StorageOverview.EMPTY
    )

    private val _permissionState = MutableStateFlow(StoragePermissionState(sdkInt = initialSdkInt))
    val permissionState: StateFlow<StoragePermissionState> = _permissionState.asStateFlow()

    private val _analyzerState = MutableStateFlow(AnalyzerFilterState())
    val analyzerState: StateFlow<AnalyzerFilterState> = _analyzerState.asStateFlow()

    /** Filtered & sorted file list for the Large Files Analyzer. */
    val analyzedFiles: StateFlow<List<ScannedFile>> = combine(
        latestSnapshot,
        _analyzerState,
        settings
    ) { snapshot, filter, appSettings ->
        val sourceFiles = snapshot?.files.orEmpty()
        if (sourceFiles.isEmpty()) return@combine emptyList()
        val effectiveMin = filter.minSizeOverrideBytes ?: appSettings.largeFileThresholdBytes
        analyzeLargeFilesUseCase(
            files = sourceFiles,
            query = LargeFileQuery(
                minSizeBytes = effectiveMin,
                category = filter.selectedCategory,
                searchQuery = filter.searchQuery,
                includeHidden = appSettings.showHiddenFiles,
                sortOption = filter.sortOption,
                sortDirection = filter.sortDirection
            )
        ).files
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList()
    )

    private val _duplicatesState = MutableStateFlow(DuplicatesUiState())
    val duplicatesState: StateFlow<DuplicatesUiState> = _duplicatesState.asStateFlow()

    private val _explorerState = MutableStateFlow(ExplorerUiState())
    val explorerState: StateFlow<ExplorerUiState> = _explorerState.asStateFlow()

    private val _pendingDeletion = MutableStateFlow<DeletionRequest?>(null)
    val pendingDeletion: StateFlow<DeletionRequest?> = _pendingDeletion.asStateFlow()

    private val _isDeleting = MutableStateFlow(false)
    val isDeleting: StateFlow<Boolean> = _isDeleting.asStateFlow()

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private var hasAutoScanned = false

    init {
        refreshBaseStatsAndFolders()
    }

    fun refreshBaseStatsAndFolders() {
        viewModelScope.launch {
            runCatching { repository.getDeviceStorageOverview() }
                .onSuccess { _baseOverview.value = it }
            runCatching { repository.refreshSafFolders() }
        }
    }

    fun updatePermissionState(state: StoragePermissionState, autoScanIfEligible: Boolean = false) {
        _permissionState.value = state
        if (autoScanIfEligible && !hasAutoScanned &&
            (state.hasAnyMediaAccess || grantedSafFolders.value.isNotEmpty())
        ) {
            hasAutoScanned = true
            startScan()
        }
    }

    fun startScan() {
        val currentPerm = _permissionState.value
        val currentSaf = grantedSafFolders.value
        hasAutoScanned = true

        viewModelScope.launch {
            runCatching { repository.getDeviceStorageOverview() }
                .onSuccess { _baseOverview.value = it }

            repository.startScan(
                includeMediaStore = currentPerm.hasAnyMediaAccess,
                settings = settings.value
            )

            // Refresh media category view in Explorer if user is viewing one
            val expLocation = _explorerState.value.location
            if (expLocation is ExplorerLocation.MediaCategoryView) {
                openMediaCategoryInExplorer(expLocation.category)
            } else if (expLocation is ExplorerLocation.SafDirectory) {
                reloadCurrentSafDirectory()
            }

            if (!currentPerm.hasAnyMediaAccess && currentSaf.isEmpty()) {
                emitEvent(
                    UiEvent.ShowMessage(
                        "Device capacity refreshed. Grant media permissions or attach a folder via SAF to index files."
                    )
                )
            }
        }
    }

    fun cancelScan() {
        repository.cancelScan()
        emitEvent(UiEvent.ShowMessage("Storage scan cancelled."))
    }

    // --- Dashboard shortcuts ---

    fun openCategoryFromDashboard(category: StorageCategory) {
        _analyzerState.update {
            it.copy(
                subTab = AnalyzerSubTab.LARGE_FILES,
                selectedCategory = category,
                minSizeOverrideBytes = 0L, // Show all indexed files in that category
                selectedUris = emptySet()
            )
        }
        emitEvent(UiEvent.NavigateTo(DroidStorageRoute.Analyzer))
    }

    fun openSafeCleanupFromDashboard() {
        _analyzerState.update {
            it.copy(
                subTab = AnalyzerSubTab.SAFE_CLEANUP,
                selectedUris = emptySet()
            )
        }
        emitEvent(UiEvent.NavigateTo(DroidStorageRoute.Analyzer))
    }

    // --- Analyzer Actions ---

    fun setAnalyzerSubTab(tab: AnalyzerSubTab) {
        _analyzerState.update { it.copy(subTab = tab, selectedUris = emptySet()) }
    }

    fun setAnalyzerSearch(query: String) {
        _analyzerState.update { it.copy(searchQuery = query) }
    }

    fun setAnalyzerCategory(category: StorageCategory?) {
        _analyzerState.update { it.copy(selectedCategory = category, selectedUris = emptySet()) }
    }

    fun setAnalyzerMinSize(bytes: Long?) {
        _analyzerState.update { it.copy(minSizeOverrideBytes = bytes, selectedUris = emptySet()) }
    }

    fun setAnalyzerSort(option: SortOption) {
        _analyzerState.update { current ->
            if (current.sortOption == option) {
                current.copy(sortDirection = current.sortDirection.toggle())
            } else {
                val defaultDir = if (option == SortOption.NAME) {
                    SortDirection.ASCENDING
                } else {
                    SortDirection.DESCENDING
                }
                current.copy(sortOption = option, sortDirection = defaultDir)
            }
        }
    }

    fun toggleAnalyzerSelection(uri: String) {
        _analyzerState.update { current ->
            val next = current.selectedUris.toMutableSet()
            if (!next.add(uri)) next.remove(uri)
            current.copy(selectedUris = next)
        }
    }

    fun selectAllAnalyzedFiles() {
        val uris = analyzedFiles.value.mapTo(LinkedHashSet()) { it.uri }
        _analyzerState.update { it.copy(selectedUris = uris) }
    }

    fun clearAnalyzerSelection() {
        _analyzerState.update { it.copy(selectedUris = emptySet()) }
    }

    fun toggleRecommendationExpanded(id: String) {
        _analyzerState.update { current ->
            current.copy(
                expandedRecommendationId = if (current.expandedRecommendationId == id) null else id
            )
        }
    }

    fun requestDeleteSelectedAnalyzerFiles() {
        val selected = _analyzerState.value.selectedUris
        if (selected.isEmpty()) return
        val files = latestSnapshot.value?.files.orEmpty().filter { it.uri in selected }
        if (files.isEmpty()) return
        requestDeletion(
            DeletionRequest(
                title = "Delete ${files.size} Selected File${if (files.size == 1) "" else "s"}?",
                files = files,
                riskNotice = "Selected files will be permanently deleted from your device storage. MediaStore files will also prompt Android's system confirmation dialog.",
                riskLevel = RiskLevel.MEDIUM
            )
        )
    }

    fun requestDeleteRecommendation(recommendation: CleanupRecommendation) {
        if (recommendation.files.isEmpty()) return
        requestDeletion(
            DeletionRequest(
                title = "Remove ${recommendation.title}?",
                files = recommendation.files,
                riskNotice = recommendation.riskNotice,
                riskLevel = recommendation.riskLevel
            )
        )
    }

    // --- Duplicates Actions ---

    fun setDuplicatesSearch(query: String) {
        _duplicatesState.update { it.copy(searchQuery = query) }
    }

    fun setDuplicatesCategory(category: StorageCategory?) {
        _duplicatesState.update { it.copy(selectedCategory = category) }
    }

    fun toggleDuplicateGroupExpanded(sha256: String) {
        _duplicatesState.update { current ->
            val next = current.expandedGroupHashes.toMutableSet()
            if (!next.add(sha256)) next.remove(sha256)
            current.copy(expandedGroupHashes = next)
        }
    }

    fun toggleDuplicateFileSelection(uri: String) {
        _duplicatesState.update { current ->
            val next = current.selectedUris.toMutableSet()
            if (!next.add(uri)) next.remove(uri)
            current.copy(selectedUris = next)
        }
    }

    /**
     * Convenience selection helper that selects redundant duplicates while strictly preserving
     * at least one copy in every group. Never deletes anything until user explicitly confirms.
     */
    fun smartSelectDuplicates(strategy: SmartSelectStrategy) {
        val groups = latestSnapshot.value?.duplicates?.groups.orEmpty()
        if (groups.isEmpty()) return

        val toSelect = LinkedHashSet<String>()
        for (group in groups) {
            if (group.files.size < 2) continue
            val ordered = when (strategy) {
                SmartSelectStrategy.KEEP_OLDEST -> group.files.sortedWith(
                    compareBy<ScannedFile> { it.lastModifiedMillis }.thenBy { it.displayPath.lowercase() }
                )
                SmartSelectStrategy.KEEP_NEWEST -> group.files.sortedWith(
                    compareByDescending<ScannedFile> { it.lastModifiedMillis }.thenBy { it.displayPath.lowercase() }
                )
                SmartSelectStrategy.KEEP_FIRST -> group.files
            }
            // Strictly drop the first (preserved) copy so at least one copy ALWAYS remains untouched
            ordered.drop(1).forEach { toSelect.add(it.uri) }
        }
        _duplicatesState.update { it.copy(selectedUris = toSelect) }
    }

    fun clearDuplicateSelection() {
        _duplicatesState.update { it.copy(selectedUris = emptySet()) }
    }

    fun requestDeleteSelectedDuplicates() {
        val selected = _duplicatesState.value.selectedUris
        if (selected.isEmpty()) return
        val groups = latestSnapshot.value?.duplicates?.groups.orEmpty()
        val files = groups.flatMap { it.files }
            .distinctBy { it.uri }
            .filter { it.uri in selected }
        if (files.isEmpty()) return

        // Warn prominently if user manually checked ALL copies of any duplicate group!
        val fullySelectedGroupCount = groups.count { group ->
            group.files.isNotEmpty() && group.files.all { it.uri in selected }
        }
        val (notice, risk) = if (fullySelectedGroupCount > 0) {
            "Warning: You selected EVERY copy in $fullySelectedGroupCount duplicate group${if (fullySelectedGroupCount == 1) "" else "s"}. No copy of those file(s) will remain on your device if you proceed." to RiskLevel.HIGH
        } else {
            "At least one identical copy will remain in each affected group. Verify folder locations before deleting." to RiskLevel.LOW
        }

        requestDeletion(
            DeletionRequest(
                title = "Delete ${files.size} Duplicate File${if (files.size == 1) "" else "s"}?",
                files = files,
                riskNotice = notice,
                riskLevel = risk
            )
        )
    }

    // --- Explorer Actions ---

    fun onSafFolderGranted(treeUri: String) {
        viewModelScope.launch {
            repository.persistSafFolderPermission(treeUri)
                .onSuccess { folder ->
                    emitEvent(UiEvent.ShowMessage("Folder granted: ${folder.displayName}"))
                    startScan()
                }
                .onFailure { err ->
                    emitEvent(
                        UiEvent.ShowMessage(
                            "Could not persist folder access: ${err.message ?: "permission denied"}",
                            isError = true
                        )
                    )
                }
        }
    }

    fun revokeSafFolder(folder: SafFolderInfo) {
        viewModelScope.launch {
            repository.releaseSafFolderPermission(folder.treeUri)
                .onSuccess {
                    val loc = _explorerState.value.location
                    if (loc is ExplorerLocation.SafDirectory && loc.rootInfo.treeUri == folder.treeUri) {
                        navigateExplorerToRoots()
                    }
                    emitEvent(UiEvent.ShowMessage("Revoked access to ${folder.displayName}"))
                }
                .onFailure { err ->
                    emitEvent(
                        UiEvent.ShowMessage(
                            "Failed to revoke access: ${err.message ?: "unknown error"}",
                            isError = true
                        )
                    )
                }
        }
    }

    fun navigateExplorerToRoots() {
        _explorerState.update {
            it.copy(
                location = ExplorerLocation.Roots,
                entries = emptyList(),
                isLoading = false,
                errorMessage = null,
                selectedUris = emptySet(),
                categoryFilter = null,
                searchQuery = ""
            )
        }
    }

    fun openSafRoot(folder: SafFolderInfo) {
        val breadcrumbs = listOf(
            BreadcrumbNode(label = "Storage", uri = null),
            BreadcrumbNode(label = folder.displayName, uri = folder.treeUri)
        )
        loadSafDirectory(
            rootInfo = folder,
            directoryUri = folder.treeUri,
            breadcrumbs = breadcrumbs
        )
    }

    fun openExplorerDirectory(entry: ExplorerEntry) {
        if (!entry.isDirectory) {
            openFile(entry.toScannedFile())
            return
        }
        val currentLoc = _explorerState.value.location as? ExplorerLocation.SafDirectory ?: return
        val updatedCrumbs = currentLoc.breadcrumbs + BreadcrumbNode(
            label = entry.name,
            uri = entry.uri
        )
        loadSafDirectory(
            rootInfo = currentLoc.rootInfo,
            directoryUri = entry.uri,
            breadcrumbs = updatedCrumbs
        )
    }

    fun navigateExplorerBreadcrumb(index: Int) {
        val currentLoc = _explorerState.value.location
        if (index <= 0) {
            navigateExplorerToRoots()
            return
        }
        if (currentLoc is ExplorerLocation.SafDirectory) {
            val target = currentLoc.breadcrumbs.getOrNull(index) ?: return
            val uri = target.uri ?: run {
                navigateExplorerToRoots()
                return
            }
            loadSafDirectory(
                rootInfo = currentLoc.rootInfo,
                directoryUri = uri,
                breadcrumbs = currentLoc.breadcrumbs.take(index + 1)
            )
        }
    }

    fun navigateExplorerUp(): Boolean {
        return when (val loc = _explorerState.value.location) {
            ExplorerLocation.Roots -> false
            is ExplorerLocation.MediaCategoryView -> {
                navigateExplorerToRoots()
                true
            }
            is ExplorerLocation.SafDirectory -> {
                if (loc.breadcrumbs.size <= 2) {
                    navigateExplorerToRoots()
                } else {
                    navigateExplorerBreadcrumb(loc.breadcrumbs.lastIndex - 1)
                }
                true
            }
        }
    }

    fun openMediaCategoryInExplorer(category: StorageCategory) {
        val includeHidden = settings.value.showHiddenFiles
        val entries = latestSnapshot.value?.files.orEmpty()
            .filter { it.category == category && (includeHidden || !it.isHidden) }
            .map { file ->
                ExplorerEntry(
                    id = file.id,
                    uri = file.uri,
                    name = file.name,
                    displayPath = file.displayPath,
                    isDirectory = false,
                    sizeBytes = file.sizeBytes,
                    mimeType = file.mimeType,
                    formatLabel = file.formatLabel,
                    category = file.category,
                    lastModifiedMillis = file.lastModifiedMillis,
                    source = file.source,
                    isHidden = file.isHidden,
                    treeRootUri = file.treeRootUri
                )
            }
        _explorerState.update {
            it.copy(
                location = ExplorerLocation.MediaCategoryView(category),
                entries = entries,
                isLoading = false,
                errorMessage = null,
                selectedUris = emptySet(),
                categoryFilter = null
            )
        }
    }

    fun reloadCurrentSafDirectory() {
        val loc = _explorerState.value.location as? ExplorerLocation.SafDirectory ?: return
        loadSafDirectory(loc.rootInfo, loc.directoryUri, loc.breadcrumbs)
    }

    private fun loadSafDirectory(
        rootInfo: SafFolderInfo,
        directoryUri: String,
        breadcrumbs: List<BreadcrumbNode>
    ) {
        _explorerState.update {
            it.copy(
                location = ExplorerLocation.SafDirectory(rootInfo, directoryUri, breadcrumbs),
                isLoading = true,
                errorMessage = null,
                selectedUris = emptySet()
            )
        }
        viewModelScope.launch {
            repository.listSafDirectory(
                treeRootUri = rootInfo.treeUri,
                directoryUri = directoryUri,
                includeHidden = settings.value.showHiddenFiles
            ).onSuccess { entries ->
                _explorerState.update {
                    it.copy(entries = entries, isLoading = false, errorMessage = null)
                }
            }.onFailure { err ->
                _explorerState.update {
                    it.copy(
                        entries = emptyList(),
                        isLoading = false,
                        errorMessage = err.message ?: "Unable to read this directory."
                    )
                }
            }
        }
    }

    fun setExplorerSearch(query: String) {
        _explorerState.update { it.copy(searchQuery = query) }
    }

    fun setExplorerCategoryFilter(category: StorageCategory?) {
        _explorerState.update { it.copy(categoryFilter = category) }
    }

    fun setExplorerSort(option: SortOption) {
        _explorerState.update { current ->
            if (current.sortOption == option) {
                current.copy(sortDirection = current.sortDirection.toggle())
            } else {
                val defaultDir = if (option == SortOption.NAME) {
                    SortDirection.ASCENDING
                } else {
                    SortDirection.DESCENDING
                }
                current.copy(sortOption = option, sortDirection = defaultDir)
            }
        }
    }

    fun toggleExplorerSelection(uri: String) {
        _explorerState.update { current ->
            val next = current.selectedUris.toMutableSet()
            if (!next.add(uri)) next.remove(uri)
            current.copy(selectedUris = next)
        }
    }

    fun clearExplorerSelection() {
        _explorerState.update { it.copy(selectedUris = emptySet()) }
    }

    fun inspectExplorerEntry(entry: ExplorerEntry) {
        _explorerState.update {
            it.copy(inspectedEntry = entry, inspectedSha256 = null, isHashingInspected = false)
        }
    }

    fun dismissInspectedEntry() {
        _explorerState.update {
            it.copy(inspectedEntry = null, inspectedSha256 = null, isHashingInspected = false)
        }
    }

    fun computeInspectedEntrySha256() {
        val entry = _explorerState.value.inspectedEntry ?: return
        if (entry.isDirectory || _explorerState.value.isHashingInspected) return
        _explorerState.update { it.copy(isHashingInspected = true, inspectedSha256 = null) }
        viewModelScope.launch {
            repository.computeFileSha256(entry.uri)
                .onSuccess { hash ->
                    if (_explorerState.value.inspectedEntry?.uri == entry.uri) {
                        _explorerState.update {
                            it.copy(inspectedSha256 = hash, isHashingInspected = false)
                        }
                    }
                }
                .onFailure { err ->
                    _explorerState.update { it.copy(isHashingInspected = false) }
                    emitEvent(
                        UiEvent.ShowMessage(
                            "Could not hash file: ${err.message ?: "unreadable"}",
                            isError = true
                        )
                    )
                }
        }
    }

    fun requestDeleteSelectedExplorerFiles() {
        val selected = _explorerState.value.selectedUris
        if (selected.isEmpty()) return
        val targets = _explorerState.value.entries
            .filter { it.uri in selected && !it.isDirectory }
            .map { it.toScannedFile() }
        if (targets.isEmpty()) return

        requestDeletion(
            DeletionRequest(
                title = "Delete ${targets.size} File${if (targets.size == 1) "" else "s"}?",
                files = targets,
                riskNotice = "This action permanently removes the selected file(s) from your device. Verify you have backups for important data.",
                riskLevel = RiskLevel.MEDIUM
            )
        )
    }

    // --- File Open & Explicit Deletion Confirmation Pipeline ---

    fun openFile(file: ScannedFile) {
        emitEvent(UiEvent.OpenFile(file))
    }

    fun requestDeleteSingleFile(file: ScannedFile) {
        requestDeletion(
            DeletionRequest(
                title = "Delete \"${file.name}\"?",
                files = listOf(file),
                riskNotice = "This file will be permanently removed. MediaStore items require final confirmation from Android's system dialog.",
                riskLevel = RiskLevel.MEDIUM
            )
        )
    }

    /**
     * Stages a deletion request for explicit user review. NEVER executes deletion directly.
     */
    fun requestDeletion(request: DeletionRequest) {
        if (request.files.isEmpty()) return
        _pendingDeletion.value = request
    }

    fun dismissPendingDeletion() {
        _pendingDeletion.value = null
    }

    /**
     * Executes deletion ONLY after the user taps confirm in [DeleteConfirmationDialog].
     */
    fun confirmPendingDeletion() {
        val request = _pendingDeletion.value ?: return
        _pendingDeletion.value = null
        _isDeleting.value = true

        viewModelScope.launch {
            try {
                val result = repository.deleteConfirmedFiles(request.files)
                val binary = settings.value.useBinaryUnits

                if (result.deletedUris.isNotEmpty()) {
                    clearDeletedFromSelections(result.deletedUris)
                    refreshExplorerAfterDeletion()
                    val freedLabel = ByteFormatter.format(result.freedBytes, binary = binary)
                    val suffix = if (result.failedCount > 0) {
                        " (${result.failedCount} failed)"
                    } else {
                        ""
                    }
                    emitEvent(
                        UiEvent.ShowMessage(
                            "Deleted ${result.deletedCount} file${if (result.deletedCount == 1) "" else "s"}, freed $freedLabel$suffix."
                        )
                    )
                } else if (result.failedCount > 0 && result.requiresSystemConfirmationUris.isEmpty()) {
                    val reason = result.failedUris.values.firstOrNull().orEmpty()
                    emitEvent(
                        UiEvent.ShowMessage(
                            "Could not delete ${result.failedCount} file(s): $reason",
                            isError = true
                        )
                    )
                }

                if (result.requiresSystemConfirmationUris.isNotEmpty()) {
                    val uriSet = result.requiresSystemConfirmationUris.toHashSet()
                    val pendingBytes = request.files
                        .filter { it.uri in uriSet }
                        .sumOf { it.sizeBytes }
                    emitEvent(
                        UiEvent.LaunchSystemDelete(
                            uris = result.requiresSystemConfirmationUris,
                            totalBytes = pendingBytes
                        )
                    )
                }
            } finally {
                _isDeleting.value = false
            }
        }
    }

    fun onSystemDeleteResult(approved: Boolean, uris: List<String>, totalBytes: Long) {
        viewModelScope.launch {
            if (approved && uris.isNotEmpty()) {
                repository.markFilesDeleted(uris)
                clearDeletedFromSelections(uris)
                refreshExplorerAfterDeletion()
                val freedLabel = ByteFormatter.format(totalBytes, binary = settings.value.useBinaryUnits)
                emitEvent(
                    UiEvent.ShowMessage(
                        "Deleted ${uris.size} media file${if (uris.size == 1) "" else "s"}, freed $freedLabel."
                    )
                )
            } else {
                emitEvent(UiEvent.ShowMessage("Deletion cancelled — no files were removed."))
            }
        }
    }

    private fun clearDeletedFromSelections(deletedUris: Collection<String>) {
        val removed = deletedUris.toHashSet()
        _analyzerState.update { it.copy(selectedUris = it.selectedUris - removed) }
        _duplicatesState.update { it.copy(selectedUris = it.selectedUris - removed) }
        _explorerState.update { state ->
            val inspectedGone = state.inspectedEntry?.uri in removed
            state.copy(
                selectedUris = state.selectedUris - removed,
                inspectedEntry = if (inspectedGone) null else state.inspectedEntry,
                inspectedSha256 = if (inspectedGone) null else state.inspectedSha256
            )
        }
    }

    private fun refreshExplorerAfterDeletion() {
        when (val loc = _explorerState.value.location) {
            is ExplorerLocation.SafDirectory -> reloadCurrentSafDirectory()
            is ExplorerLocation.MediaCategoryView -> openMediaCategoryInExplorer(loc.category)
            ExplorerLocation.Roots -> Unit
        }
    }

    // --- Settings Actions ---

    fun updateLargeFileThreshold(bytes: Long) {
        viewModelScope.launch { repository.updateLargeFileThreshold(bytes) }
    }

    fun updateMinDuplicateSize(bytes: Long) {
        viewModelScope.launch { repository.updateMinDuplicateSize(bytes) }
    }

    fun updateShowHiddenFiles(show: Boolean) {
        viewModelScope.launch {
            repository.updateShowHiddenFiles(show)
            val loc = _explorerState.value.location
            if (loc is ExplorerLocation.SafDirectory) {
                reloadCurrentSafDirectory()
            } else if (loc is ExplorerLocation.MediaCategoryView) {
                openMediaCategoryInExplorer(loc.category)
            }
        }
    }

    fun updateUseBinaryUnits(binary: Boolean) {
        viewModelScope.launch { repository.updateUseBinaryUnits(binary) }
    }

    fun updateHashVerificationMode(mode: HashVerificationMode) {
        viewModelScope.launch { repository.updateHashVerificationMode(mode) }
    }

    fun notifyMessage(message: String, isError: Boolean = false) {
        emitEvent(UiEvent.ShowMessage(message, isError))
    }

    private fun emitEvent(event: UiEvent) {
        _events.tryEmit(event)
    }

    class Factory(
        private val repository: StorageRepository,
        private val analyzeLargeFilesUseCase: AnalyzeLargeFilesUseCase,
        private val sdkInt: Int
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(
                repository = repository,
                analyzeLargeFilesUseCase = analyzeLargeFilesUseCase,
                initialSdkInt = sdkInt
            ) as T
        }
    }
}
