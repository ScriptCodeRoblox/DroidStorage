package com.droidstorage.app.domain.model

enum class HashVerificationMode(val label: String, val description: String) {
    FAST_TWO_STAGE(
        label = "Two-Stage SHA-256 (Recommended)",
        description = "Groups by exact size, checks head+tail sample hashes, then confirms matches with full SHA-256."
    ),
    STRICT_FULL(
        label = "Full SHA-256 Only",
        description = "Groups by exact size and computes full streaming SHA-256 immediately for every candidate."
    )
}

enum class SmartSelectStrategy(val label: String) {
    KEEP_OLDEST("Keep Oldest"),
    KEEP_NEWEST("Keep Newest"),
    KEEP_FIRST("Keep First")
}

data class DuplicateGroup(
    val sha256: String,
    val fileSizeBytes: Long,
    val files: List<ScannedFile>
) {
    val duplicateCount: Int
        get() = (files.size - 1).coerceAtLeast(0)

    val totalGroupBytes: Long
        get() = fileSizeBytes * files.size

    val reclaimableBytes: Long
        get() = fileSizeBytes * duplicateCount

    val primaryCategory: StorageCategory
        get() = files.firstOrNull()?.category ?: StorageCategory.OTHER
}

data class DuplicateScanSummary(
    val groups: List<DuplicateGroup>,
    val candidatesEvaluated: Int,
    val filesHashedPartial: Int,
    val filesHashedFull: Int,
    val unreadableFilesSkipped: Int
) {
    val totalDuplicateFiles: Int
        get() = groups.sumOf { it.duplicateCount }

    val totalWastedBytes: Long
        get() = groups.sumOf { it.reclaimableBytes }

    companion object {
        val EMPTY = DuplicateScanSummary(
            groups = emptyList(),
            candidatesEvaluated = 0,
            filesHashedPartial = 0,
            filesHashedFull = 0,
            unreadableFilesSkipped = 0
        )
    }
}
