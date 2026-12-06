package com.droidstorage.app.domain.model

data class SafFolderInfo(
    val treeUri: String,
    val displayName: String,
    val canRead: Boolean,
    val canWrite: Boolean,
    val grantedAtMillis: Long
)

data class ExplorerEntry(
    val id: String,
    val uri: String,
    val name: String,
    val displayPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val mimeType: String,
    val formatLabel: String,
    val category: StorageCategory,
    val lastModifiedMillis: Long,
    val source: FileSource,
    val isHidden: Boolean,
    val childCount: Int? = null,
    val treeRootUri: String? = null
) {
    fun toScannedFile(): ScannedFile = ScannedFile(
        id = id,
        uri = uri,
        name = name,
        displayPath = displayPath,
        relativeFolder = displayPath.substringBeforeLast('/', "Shared Storage"),
        sizeBytes = sizeBytes,
        mimeType = mimeType,
        formatLabel = formatLabel,
        category = category,
        lastModifiedMillis = lastModifiedMillis,
        source = source,
        isHidden = isHidden,
        treeRootUri = treeRootUri
    )
}

data class BreadcrumbNode(
    val label: String,
    val uri: String?,
    val virtualCategory: StorageCategory? = null
)

sealed interface ExplorerLocation {
    data object Roots : ExplorerLocation
    data class SafDirectory(
        val rootInfo: SafFolderInfo,
        val directoryUri: String,
        val breadcrumbs: List<BreadcrumbNode>
    ) : ExplorerLocation
    data class MediaCategoryView(
        val category: StorageCategory
    ) : ExplorerLocation
}
