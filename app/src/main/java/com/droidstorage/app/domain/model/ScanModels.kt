package com.droidstorage.app.domain.model

enum class ScanPhase(val label: String) {
    IDLE("Ready"),
    READING_STATS("Reading device storage telemetry"),
    SCANNING_MEDIA_STORE("Scanning MediaStore shared collections"),
    SCANNING_SAF_FOLDERS("Scanning granted SAF folders"),
    DETECTING_DUPLICATES("Hashing candidates for duplicates"),
    BUILDING_RECOMMENDATIONS("Analyzing safe cleanup opportunities"),
    COMPLETED("Scan complete"),
    CANCELLED("Scan cancelled"),
    ERROR("Scan failed")
}

data class ScanProgress(
    val phase: ScanPhase = ScanPhase.IDLE,
    val fraction: Float = 0f,
    val filesDiscovered: Int = 0,
    val filesHashed: Int = 0,
    val totalHashCandidates: Int = 0,
    val detail: String = ""
)

data class ScanSnapshot(
    val overview: StorageOverview,
    val categories: List<CategoryBreakdown>,
    val files: List<ScannedFile>,
    val duplicates: DuplicateScanSummary,
    val recommendations: List<CleanupRecommendation>,
    val scannedAtMillis: Long,
    val durationMillis: Long,
    val warnings: List<String> = emptyList(),
    val includedMediaStore: Boolean = false,
    val safFoldersScanned: Int = 0
) {
    val hasIndexedFiles: Boolean
        get() = files.isNotEmpty()
}

sealed interface ScanState {
    data object Idle : ScanState
    data class Scanning(val progress: ScanProgress) : ScanState
    data class Completed(val snapshot: ScanSnapshot) : ScanState
    data class Cancelled(val previousSnapshot: ScanSnapshot?) : ScanState
    data class Error(val message: String, val previousSnapshot: ScanSnapshot?) : ScanState
}

data class AppSettings(
    val largeFileThresholdBytes: Long = DEFAULT_LARGE_FILE_THRESHOLD_BYTES,
    val minDuplicateSizeBytes: Long = DEFAULT_MIN_DUPLICATE_SIZE_BYTES,
    val showHiddenFiles: Boolean = false,
    val useBinaryUnits: Boolean = false,
    val hashVerificationMode: HashVerificationMode = HashVerificationMode.FAST_TWO_STAGE,
    val lastScanTimestampMillis: Long = 0L
) {
    companion object {
        const val DEFAULT_LARGE_FILE_THRESHOLD_BYTES = 25L * 1000L * 1000L // 25 MB
        const val DEFAULT_MIN_DUPLICATE_SIZE_BYTES = 64L * 1000L // 64 KB
    }
}
