package com.droidstorage.app.domain.model

enum class CleanupType(val label: String) {
    DUPLICATE_COPIES("Duplicate Copies"),
    EMPTY_FILES("Empty Files (0 B)"),
    TEMPORARY_FILES("Temporary & Backup Files"),
    LOG_FILES("Log Files"),
    APK_INSTALLERS("App Installer Packages"),
    LARGE_ARCHIVES("Large Archives"),
    OVERSIZED_FILES("Oversized Files")
}

enum class RiskLevel(val label: String, val guidance: String) {
    LOW(
        label = "Low Risk",
        guidance = "Generally safe to remove after verifying you do not need these items."
    ),
    MEDIUM(
        label = "Review Carefully",
        guidance = "May include installers, logs, or archives you intentionally kept. Inspect before deleting."
    ),
    HIGH(
        label = "Personal Content",
        guidance = "Likely contains irreplaceable media or documents. Confirm backups exist before deleting."
    )
}

data class CleanupRecommendation(
    val id: String,
    val type: CleanupType,
    val title: String,
    val description: String,
    val riskNotice: String,
    val riskLevel: RiskLevel,
    val files: List<ScannedFile>,
    val reclaimableBytes: Long
) {
    val fileCount: Int
        get() = files.size
}
