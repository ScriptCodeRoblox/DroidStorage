package com.droidstorage.app.domain.model

data class DeletionRequest(
    val title: String,
    val files: List<ScannedFile>,
    val riskNotice: String,
    val riskLevel: RiskLevel = RiskLevel.MEDIUM
) {
    val totalBytes: Long
        get() = files.sumOf { it.sizeBytes }

    val count: Int
        get() = files.size
}

data class DeletionResult(
    val deletedUris: List<String>,
    val failedUris: Map<String, String>,
    val freedBytes: Long,
    val requiresSystemConfirmationUris: List<String> = emptyList()
) {
    val deletedCount: Int
        get() = deletedUris.size

    val failedCount: Int
        get() = failedUris.size
}
