package com.droidstorage.app

import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.DeletionResult
import com.droidstorage.app.domain.model.ExplorerEntry
import com.droidstorage.app.domain.model.FileSource
import com.droidstorage.app.domain.model.HashVerificationMode
import com.droidstorage.app.domain.model.SafFolderInfo
import com.droidstorage.app.domain.model.ScanSnapshot
import com.droidstorage.app.domain.model.ScanState
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.domain.model.StorageOverview
import com.droidstorage.app.domain.repository.StorageRepository
import com.droidstorage.app.util.FileCategoryClassifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object TestFixtures {

    fun sampleFile(
        id: String = "file_1",
        uri: String = "content://media/external/file/$id",
        name: String = "sample.mp4",
        relativeFolder: String = "Download",
        sizeBytes: Long = 10_000_000L,
        mimeType: String = "video/mp4",
        category: StorageCategory = FileCategoryClassifier.classify(name, mimeType),
        lastModifiedMillis: Long = 1_700_000_000_000L,
        source: FileSource = FileSource.MEDIA_STORE,
        isHidden: Boolean = name.startsWith(".")
    ): ScannedFile = ScannedFile(
        id = id,
        uri = uri,
        name = name,
        displayPath = "$relativeFolder/$name",
        relativeFolder = relativeFolder,
        sizeBytes = sizeBytes,
        mimeType = mimeType,
        formatLabel = FileCategoryClassifier.formatLabel(name, mimeType),
        category = category,
        lastModifiedMillis = lastModifiedMillis,
        source = source,
        isHidden = isHidden
    )

    fun sampleOverview(
        totalBytes: Long = 128_000_000_000L,
        usedBytes: Long = 64_000_000_000L,
        indexedBytes: Long = 12_000_000_000L,
        indexedCount: Int = 250
    ): StorageOverview = StorageOverview(
        totalBytes = totalBytes,
        usedBytes = usedBytes,
        availableBytes = (totalBytes - usedBytes).coerceAtLeast(0L),
        indexedBytes = indexedBytes,
        indexedFileCount = indexedCount
    )
}

class FakeStorageRepository(
    initialOverview: StorageOverview = TestFixtures.sampleOverview(),
    initialSnapshot: ScanSnapshot? = null
) : StorageRepository {

    private val _scanState = MutableStateFlow<ScanState>(
        if (initialSnapshot != null) ScanState.Completed(initialSnapshot) else ScanState.Idle
    )
    override val scanState: StateFlow<ScanState> = _scanState.asStateFlow()

    private val _latestSnapshot = MutableStateFlow(initialSnapshot)
    override val latestSnapshot: StateFlow<ScanSnapshot?> = _latestSnapshot.asStateFlow()

    private val _grantedSafFolders = MutableStateFlow<List<SafFolderInfo>>(emptyList())
    override val grantedSafFolders: StateFlow<List<SafFolderInfo>> = _grantedSafFolders.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    override val settings: Flow<AppSettings> = _settings.asStateFlow()

    var overviewToReturn: StorageOverview = initialOverview
    var deleteInvocations = mutableListOf<List<ScannedFile>>()
    var markedDeletedInvocations = mutableListOf<List<String>>()
    var deleteResultFactory: (List<ScannedFile>) -> DeletionResult = { files ->
        DeletionResult(
            deletedUris = files.map { it.uri },
            failedUris = emptyMap(),
            freedBytes = files.sumOf { it.sizeBytes }
        )
    }
    var scanCallCount = 0
    var cancelCallCount = 0
    var lastIncludeMediaStore: Boolean? = null
    var safDirectoryEntries: Map<String, List<ExplorerEntry>> = emptyMap()
    var sha256ByUri: Map<String, String> = emptyMap()

    fun setSnapshot(snapshot: ScanSnapshot?) {
        _latestSnapshot.value = snapshot
        _scanState.value = if (snapshot != null) ScanState.Completed(snapshot) else ScanState.Idle
    }

    override suspend fun getDeviceStorageOverview(): StorageOverview = overviewToReturn

    override suspend fun startScan(includeMediaStore: Boolean, settings: AppSettings) {
        scanCallCount++
        lastIncludeMediaStore = includeMediaStore
    }

    override fun cancelScan() {
        cancelCallCount++
        _scanState.value = ScanState.Cancelled(_latestSnapshot.value)
    }

    override suspend fun refreshSafFolders(): List<SafFolderInfo> = _grantedSafFolders.value

    override suspend fun persistSafFolderPermission(treeUri: String): Result<SafFolderInfo> {
        val folder = SafFolderInfo(
            treeUri = treeUri,
            displayName = treeUri.substringAfterLast('/').ifBlank { "Folder" },
            canRead = true,
            canWrite = true,
            grantedAtMillis = 1_700_000_000_000L
        )
        _grantedSafFolders.value = _grantedSafFolders.value + folder
        return Result.success(folder)
    }

    override suspend fun releaseSafFolderPermission(treeUri: String): Result<Unit> {
        _grantedSafFolders.value = _grantedSafFolders.value.filterNot { it.treeUri == treeUri }
        return Result.success(Unit)
    }

    override suspend fun listSafDirectory(
        treeRootUri: String,
        directoryUri: String,
        includeHidden: Boolean
    ): Result<List<ExplorerEntry>> {
        val items = safDirectoryEntries[directoryUri].orEmpty()
            .filter { includeHidden || !it.isHidden }
        return Result.success(items)
    }

    override suspend fun computeFileSha256(uri: String): Result<String> {
        val hash = sha256ByUri[uri]
            ?: return Result.failure(IllegalStateException("Missing mock hash for $uri"))
        return Result.success(hash)
    }

    override suspend fun deleteConfirmedFiles(files: List<ScannedFile>): DeletionResult {
        deleteInvocations.add(files)
        val result = deleteResultFactory(files)
        if (result.deletedUris.isNotEmpty()) {
            markFilesDeleted(result.deletedUris)
        }
        return result
    }

    override suspend fun markFilesDeleted(deletedUris: Collection<String>) {
        val list = deletedUris.toList()
        markedDeletedInvocations.add(list)
        val removed = list.toSet()
        val snap = _latestSnapshot.value ?: return
        val remainingFiles = snap.files.filterNot { it.uri in removed }
        val remainingGroups = snap.duplicates.groups.mapNotNull { g ->
            val left = g.files.filterNot { it.uri in removed }
            if (left.size >= 2) g.copy(files = left) else null
        }
        _latestSnapshot.value = snap.copy(
            files = remainingFiles,
            duplicates = snap.duplicates.copy(groups = remainingGroups)
        )
    }

    override suspend fun updateLargeFileThreshold(bytes: Long) {
        _settings.value = _settings.value.copy(largeFileThresholdBytes = bytes)
    }

    override suspend fun updateMinDuplicateSize(bytes: Long) {
        _settings.value = _settings.value.copy(minDuplicateSizeBytes = bytes)
    }

    override suspend fun updateShowHiddenFiles(show: Boolean) {
        _settings.value = _settings.value.copy(showHiddenFiles = show)
    }

    override suspend fun updateUseBinaryUnits(binary: Boolean) {
        _settings.value = _settings.value.copy(useBinaryUnits = binary)
    }

    override suspend fun updateHashVerificationMode(mode: HashVerificationMode) {
        _settings.value = _settings.value.copy(hashVerificationMode = mode)
    }
}
