package com.droidstorage.app.domain.repository

import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.DeletionResult
import com.droidstorage.app.domain.model.ExplorerEntry
import com.droidstorage.app.domain.model.HashVerificationMode
import com.droidstorage.app.domain.model.SafFolderInfo
import com.droidstorage.app.domain.model.ScanSnapshot
import com.droidstorage.app.domain.model.ScanState
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.StorageOverview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface StorageRepository {
    val scanState: StateFlow<ScanState>
    val latestSnapshot: StateFlow<ScanSnapshot?>
    val grantedSafFolders: StateFlow<List<SafFolderInfo>>
    val settings: Flow<AppSettings>

    suspend fun getDeviceStorageOverview(): StorageOverview

    suspend fun startScan(
        includeMediaStore: Boolean,
        settings: AppSettings
    )

    fun cancelScan()

    suspend fun refreshSafFolders(): List<SafFolderInfo>

    suspend fun persistSafFolderPermission(treeUri: String): Result<SafFolderInfo>

    suspend fun releaseSafFolderPermission(treeUri: String): Result<Unit>

    suspend fun listSafDirectory(
        treeRootUri: String,
        directoryUri: String,
        includeHidden: Boolean
    ): Result<List<ExplorerEntry>>

    suspend fun computeFileSha256(uri: String): Result<String>

    suspend fun deleteConfirmedFiles(files: List<ScannedFile>): DeletionResult

    suspend fun markFilesDeleted(deletedUris: Collection<String>)

    suspend fun updateLargeFileThreshold(bytes: Long)
    suspend fun updateMinDuplicateSize(bytes: Long)
    suspend fun updateShowHiddenFiles(show: Boolean)
    suspend fun updateUseBinaryUnits(binary: Boolean)
    suspend fun updateHashVerificationMode(mode: HashVerificationMode)
}
