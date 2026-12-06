package com.droidstorage.app.data.repository

import com.droidstorage.app.data.preferences.PreferencesRepository
import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.DeletionResult
import com.droidstorage.app.domain.model.DuplicateGroup
import com.droidstorage.app.domain.model.ExplorerEntry
import com.droidstorage.app.domain.model.HashVerificationMode
import com.droidstorage.app.domain.model.SafFolderInfo
import com.droidstorage.app.domain.model.ScanSnapshot
import com.droidstorage.app.domain.model.ScanState
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.StorageOverview
import com.droidstorage.app.domain.repository.StorageRepository
import com.droidstorage.app.domain.usecase.BuildCleanupRecommendationsUseCase
import com.droidstorage.app.scanner.ContentHasher
import com.droidstorage.app.scanner.StorageScanCoordinator
import com.droidstorage.app.storage.DeviceStorageStatsProvider
import com.droidstorage.app.storage.FileOperationsManager
import com.droidstorage.app.storage.SafStorageDataSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Concrete [StorageRepository] coordinating real Android storage scans, throttled progress
 * emission, SAF persistable folder permissions, on-demand SHA-256 hashing, and immediate
 * post-deletion snapshot reconciliation.
 */
class StorageRepositoryImpl(
    private val statsProvider: DeviceStorageStatsProvider,
    private val safDataSource: SafStorageDataSource,
    private val fileOperationsManager: FileOperationsManager,
    private val contentHasher: ContentHasher,
    private val scanCoordinator: StorageScanCoordinator,
    private val buildRecommendationsUseCase: BuildCleanupRecommendationsUseCase,
    private val preferencesRepository: PreferencesRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : StorageRepository {

    private val repositoryScope = CoroutineScope(SupervisorJob() + ioDispatcher)

    private val _scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    override val scanState: StateFlow<ScanState> = _scanState.asStateFlow()

    private val _latestSnapshot = MutableStateFlow<ScanSnapshot?>(null)
    override val latestSnapshot: StateFlow<ScanSnapshot?> = _latestSnapshot.asStateFlow()

    private val _grantedSafFolders = MutableStateFlow<List<SafFolderInfo>>(emptyList())
    override val grantedSafFolders: StateFlow<List<SafFolderInfo>> = _grantedSafFolders.asStateFlow()

    override val settings: Flow<AppSettings> = preferencesRepository.settings

    @Volatile
    private var activeScanJob: Job? = null

    override suspend fun getDeviceStorageOverview(): StorageOverview {
        return statsProvider.readOverview()
    }

    override suspend fun startScan(
        includeMediaStore: Boolean,
        settings: AppSettings
    ) {
        // Cancel any previously running scan cleanly before launching a new one
        activeScanJob?.cancel()

        val folders = refreshSafFolders()
        var lastEmissionMillis = 0L

        val job = repositoryScope.launch {
            try {
                val snapshot = scanCoordinator.executeScan(
                    includeMediaStore = includeMediaStore,
                    safFolders = folders,
                    settings = settings
                ) { progress ->
                    val now = System.currentTimeMillis()
                    val isPhaseBoundary = (_scanState.value as? ScanState.Scanning)
                        ?.progress?.phase != progress.phase
                    if (isPhaseBoundary || progress.fraction >= 1f || now - lastEmissionMillis >= PROGRESS_THROTTLE_MS) {
                        lastEmissionMillis = now
                        _scanState.value = ScanState.Scanning(progress)
                    }
                }
                _latestSnapshot.value = snapshot
                _scanState.value = ScanState.Completed(snapshot)
                preferencesRepository.setLastScanTimestamp(snapshot.scannedAtMillis)
            } catch (_: CancellationException) {
                _scanState.value = ScanState.Cancelled(_latestSnapshot.value)
            } catch (t: Throwable) {
                _scanState.value = ScanState.Error(
                    message = t.message ?: "Unexpected error while scanning storage.",
                    previousSnapshot = _latestSnapshot.value
                )
            }
        }
        activeScanJob = job
        job.join()
    }

    override fun cancelScan() {
        activeScanJob?.cancel()
        activeScanJob = null
        if (_scanState.value is ScanState.Scanning) {
            _scanState.value = ScanState.Cancelled(_latestSnapshot.value)
        }
    }

    override suspend fun refreshSafFolders(): List<SafFolderInfo> {
        val folders = safDataSource.getPersistedFolders()
        _grantedSafFolders.value = folders
        return folders
    }

    override suspend fun persistSafFolderPermission(treeUri: String): Result<SafFolderInfo> {
        val result = safDataSource.persistPermission(treeUri)
        if (result.isSuccess) {
            refreshSafFolders()
        }
        return result
    }

    override suspend fun releaseSafFolderPermission(treeUri: String): Result<Unit> {
        val result = safDataSource.releasePermission(treeUri)
        if (result.isSuccess) {
            refreshSafFolders()
        }
        return result
    }

    override suspend fun listSafDirectory(
        treeRootUri: String,
        directoryUri: String,
        includeHidden: Boolean
    ): Result<List<ExplorerEntry>> {
        return safDataSource.listDirectory(
            treeRootUriString = treeRootUri,
            directoryUriString = directoryUri,
            includeHidden = includeHidden
        )
    }

    override suspend fun computeFileSha256(uri: String): Result<String> = withContext(ioDispatcher) {
        runCatching {
            contentHasher.computeFullSha256(uri)
                ?: throw IllegalStateException("Unable to read file stream for SHA-256 verification.")
        }
    }

    override suspend fun deleteConfirmedFiles(files: List<ScannedFile>): DeletionResult {
        val result = fileOperationsManager.deleteFiles(files)
        if (result.deletedUris.isNotEmpty()) {
            markFilesDeleted(result.deletedUris)
        }
        return result
    }

    override suspend fun markFilesDeleted(deletedUris: Collection<String>) {
        if (deletedUris.isEmpty()) return
        val removedSet = deletedUris.toHashSet()
        val current = _latestSnapshot.value ?: return

        val updatedFiles = current.files.filterNot { it.uri in removedSet }
        val updatedGroups: List<DuplicateGroup> = current.duplicates.groups.mapNotNull { group ->
            val remaining = group.files.filterNot { it.uri in removedSet }
            if (remaining.size >= 2) group.copy(files = remaining) else null
        }
        val updatedDuplicates = current.duplicates.copy(groups = updatedGroups)
        val updatedCategories = StorageScanCoordinator.buildCategoryBreakdowns(updatedFiles)

        val currentSettings = runCatching { settings.first() }.getOrDefault(AppSettings())
        val updatedRecommendations = buildRecommendationsUseCase(
            files = updatedFiles,
            duplicates = updatedDuplicates,
            largeFileThresholdBytes = currentSettings.largeFileThresholdBytes
        )

        val freshStats = runCatching { statsProvider.readOverview() }
            .getOrDefault(current.overview)
        val updatedOverview = freshStats.copy(
            indexedBytes = updatedFiles.sumOf { it.sizeBytes },
            indexedFileCount = updatedFiles.size
        )

        val updatedSnapshot = current.copy(
            overview = updatedOverview,
            categories = updatedCategories,
            files = updatedFiles,
            duplicates = updatedDuplicates,
            recommendations = updatedRecommendations
        )

        _latestSnapshot.value = updatedSnapshot
        if (_scanState.value is ScanState.Completed) {
            _scanState.value = ScanState.Completed(updatedSnapshot)
        }
    }

    override suspend fun updateLargeFileThreshold(bytes: Long) =
        preferencesRepository.setLargeFileThreshold(bytes)

    override suspend fun updateMinDuplicateSize(bytes: Long) =
        preferencesRepository.setMinDuplicateSize(bytes)

    override suspend fun updateShowHiddenFiles(show: Boolean) =
        preferencesRepository.setShowHiddenFiles(show)

    override suspend fun updateUseBinaryUnits(binary: Boolean) =
        preferencesRepository.setUseBinaryUnits(binary)

    override suspend fun updateHashVerificationMode(mode: HashVerificationMode) =
        preferencesRepository.setHashVerificationMode(mode)

    companion object {
        private const val PROGRESS_THROTTLE_MS = 80L
    }
}
