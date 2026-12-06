package com.droidstorage.app.domain.model

enum class StorageCategory(val displayName: String, val shortName: String) {
    IMAGES("Images", "Images"),
    VIDEOS("Videos", "Videos"),
    AUDIO("Audio", "Audio"),
    DOCUMENTS("Documents", "Docs"),
    ARCHIVES("Archives", "Archives"),
    OTHER("Other Files", "Other")
}

enum class FileSource(val label: String) {
    MEDIA_STORE("MediaStore"),
    SAF_TREE("SAF Folder")
}

enum class SortOption(val label: String) {
    SIZE("Size"),
    NAME("Name"),
    DATE_MODIFIED("Modified Date"),
    TYPE("Format")
}

enum class SortDirection(val label: String) {
    DESCENDING("Descending"),
    ASCENDING("Ascending");

    fun toggle(): SortDirection =
        if (this == DESCENDING) ASCENDING else DESCENDING
}

data class ScannedFile(
    val id: String,
    val uri: String,
    val name: String,
    val displayPath: String,
    val relativeFolder: String,
    val sizeBytes: Long,
    val mimeType: String,
    val formatLabel: String,
    val category: StorageCategory,
    val lastModifiedMillis: Long,
    val source: FileSource,
    val isHidden: Boolean = false,
    val treeRootUri: String? = null
) {
    val dedupKey: String
        get() = "${displayPath.lowercase()}|$sizeBytes"
}

data class CategoryBreakdown(
    val category: StorageCategory,
    val totalBytes: Long,
    val fileCount: Int
)

data class VolumeInfo(
    val id: String,
    val label: String,
    val isPrimary: Boolean,
    val isRemovable: Boolean,
    val isEmulated: Boolean,
    val state: String,
    val totalBytes: Long?,
    val availableBytes: Long?
) {
    val usedBytes: Long?
        get() = if (totalBytes != null && availableBytes != null) {
            (totalBytes - availableBytes).coerceAtLeast(0L)
        } else {
            null
        }
}

data class StorageOverview(
    val totalBytes: Long,
    val usedBytes: Long,
    val availableBytes: Long,
    val indexedBytes: Long,
    val indexedFileCount: Int,
    val volumes: List<VolumeInfo> = emptyList()
) {
    /**
     * Bytes reported used by the filesystem that are outside user-accessible shared storage
     * (Android OS, installed apps, private app data, or ungranted folders).
     */
    val unindexedOrSystemBytes: Long
        get() = (usedBytes - indexedBytes).coerceAtLeast(0L)

    val usedRatio: Float
        get() = if (totalBytes > 0L) {
            (usedBytes.toDouble() / totalBytes.toDouble()).toFloat().coerceIn(0f, 1f)
        } else {
            0f
        }

    companion object {
        val EMPTY = StorageOverview(
            totalBytes = 0L,
            usedBytes = 0L,
            availableBytes = 0L,
            indexedBytes = 0L,
            indexedFileCount = 0,
            volumes = emptyList()
        )
    }
}
