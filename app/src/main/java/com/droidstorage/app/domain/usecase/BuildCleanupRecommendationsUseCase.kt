package com.droidstorage.app.domain.usecase

import com.droidstorage.app.domain.model.CleanupRecommendation
import com.droidstorage.app.domain.model.CleanupType
import com.droidstorage.app.domain.model.DuplicateScanSummary
import com.droidstorage.app.domain.model.RiskLevel
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.util.FileCategoryClassifier

/**
 * Generates transparent, conservative cleanup recommendations from real scanned storage data.
 * Never deletes anything automatically and always attaches plain-language risk explanations.
 */
class BuildCleanupRecommendationsUseCase {

    operator fun invoke(
        files: List<ScannedFile>,
        duplicates: DuplicateScanSummary,
        largeFileThresholdBytes: Long = DEFAULT_OVERSIZED_THRESHOLD_BYTES,
        largeArchiveThresholdBytes: Long = DEFAULT_ARCHIVE_THRESHOLD_BYTES
    ): List<CleanupRecommendation> {
        val recommendations = mutableListOf<CleanupRecommendation>()

        // 1. Verified duplicate copies (proposes redundant copies only — always keeps 1 copy per group)
        if (duplicates.groups.isNotEmpty()) {
            val redundantCopies = duplicates.groups.flatMap { group ->
                // Groups are sorted oldest-first; keep index 0 as reference copy by default
                group.files.drop(1)
            }
            if (redundantCopies.isNotEmpty()) {
                recommendations.add(
                    CleanupRecommendation(
                        id = "cleanup_duplicates",
                        type = CleanupType.DUPLICATE_COPIES,
                        title = "Verified Duplicate Copies",
                        description = "${duplicates.groups.size} identical file groups confirmed by SHA-256. Removing redundant copies preserves at least one original per group.",
                        riskNotice = "Check which folder copy you want to keep before deleting (e.g., an organized album vs. Downloads). Deletion is permanent unless supported by device trash.",
                        riskLevel = RiskLevel.LOW,
                        files = redundantCopies.sortedByDescending { it.sizeBytes },
                        reclaimableBytes = redundantCopies.sumOf { it.sizeBytes }
                    )
                )
            }
        }

        // 2. Temporary, partial download & backup files
        val tempFiles = files
            .filter { FileCategoryClassifier.isTemporaryOrBackupFile(it.name) }
            .sortedByDescending { it.sizeBytes }
        if (tempFiles.isNotEmpty()) {
            recommendations.add(
                CleanupRecommendation(
                    id = "cleanup_temp_files",
                    type = CleanupType.TEMPORARY_FILES,
                    title = "Temporary & Incomplete Files",
                    description = "Leftover .tmp, .bak, .part, .crdownload, or desktop metadata files found in accessible folders.",
                    riskNotice = "Make sure no active download or editor is currently writing to a .part or .tmp file before removing it.",
                    riskLevel = RiskLevel.LOW,
                    files = tempFiles,
                    reclaimableBytes = tempFiles.sumOf { it.sizeBytes }
                )
            )
        }

        // 3. Empty 0-byte files
        val emptyFiles = files
            .filter { it.sizeBytes == 0L && !it.isHidden }
            .sortedBy { it.name.lowercase() }
        if (emptyFiles.isNotEmpty()) {
            recommendations.add(
                CleanupRecommendation(
                    id = "cleanup_empty_files",
                    type = CleanupType.EMPTY_FILES,
                    title = "Empty (0-Byte) Files",
                    description = "Zero-length files that clutter folders without storing data (hidden marker files like .nomedia are automatically excluded).",
                    riskNotice = "Some apps occasionally use empty placeholder files. Review file paths if unsure.",
                    riskLevel = RiskLevel.LOW,
                    files = emptyFiles,
                    reclaimableBytes = 0L
                )
            )
        }

        // 4. Standalone Android installer packages (.apk, .apks, .xapk)
        val apkFiles = files
            .filter { FileCategoryClassifier.isInstallerPackage(it.name, it.mimeType) }
            .sortedByDescending { it.sizeBytes }
        if (apkFiles.isNotEmpty()) {
            recommendations.add(
                CleanupRecommendation(
                    id = "cleanup_apk_installers",
                    type = CleanupType.APK_INSTALLERS,
                    title = "APK Installer Packages",
                    description = "Downloaded Android package files that remain in storage after installation.",
                    riskNotice = "Deleting an APK does NOT uninstall the app, but you would need to re-download the package to reinstall offline later.",
                    riskLevel = RiskLevel.MEDIUM,
                    files = apkFiles,
                    reclaimableBytes = apkFiles.sumOf { it.sizeBytes }
                )
            )
        }

        // 5. Log files
        val logFiles = files
            .filter { FileCategoryClassifier.isLogFile(it.name) && it.sizeBytes > 0L }
            .sortedByDescending { it.sizeBytes }
        if (logFiles.isNotEmpty()) {
            recommendations.add(
                CleanupRecommendation(
                    id = "cleanup_log_files",
                    type = CleanupType.LOG_FILES,
                    title = "Diagnostic Log Files",
                    description = "Plain-text .log records stored in shared or granted folders.",
                    riskNotice = "Safe to delete unless you are actively troubleshooting an app or retaining audit logs.",
                    riskLevel = RiskLevel.LOW,
                    files = logFiles,
                    reclaimableBytes = logFiles.sumOf { it.sizeBytes }
                )
            )
        }

        // 6. Large compressed archives
        val largeArchives = files
            .filter {
                it.category == StorageCategory.ARCHIVES &&
                    it.sizeBytes >= largeArchiveThresholdBytes
            }
            .sortedByDescending { it.sizeBytes }
        if (largeArchives.isNotEmpty()) {
            recommendations.add(
                CleanupRecommendation(
                    id = "cleanup_large_archives",
                    type = CleanupType.LARGE_ARCHIVES,
                    title = "Large Compressed Archives",
                    description = "ZIP, RAR, 7Z, TAR, or disk image files that may already have been extracted elsewhere.",
                    riskNotice = "Confirm the contents are extracted or backed up before deleting — archives often bundle important project or media backups.",
                    riskLevel = RiskLevel.MEDIUM,
                    files = largeArchives,
                    reclaimableBytes = largeArchives.sumOf { it.sizeBytes }
                )
            )
        }

        // 7. Oversized personal files (review-only high awareness)
        val effectiveOversized = largeFileThresholdBytes.coerceAtLeast(DEFAULT_MIN_OVERSIZED_BYTES) * 2L
        val oversized = files
            .filter {
                it.sizeBytes >= effectiveOversized &&
                    it.category != StorageCategory.ARCHIVES &&
                    !FileCategoryClassifier.isInstallerPackage(it.name, it.mimeType)
            }
            .sortedByDescending { it.sizeBytes }
        if (oversized.isNotEmpty()) {
            recommendations.add(
                CleanupRecommendation(
                    id = "cleanup_oversized_files",
                    type = CleanupType.OVERSIZED_FILES,
                    title = "Oversized Media & Files",
                    description = "Your largest individual videos, recordings, or downloads occupying a significant share of storage.",
                    riskNotice = "High impact personal content. Back up irreplaceable videos or documents to cloud or external storage before deleting.",
                    riskLevel = RiskLevel.HIGH,
                    files = oversized,
                    reclaimableBytes = oversized.sumOf { it.sizeBytes }
                )
            )
        }

        return recommendations.sortedWith(
            compareByDescending<CleanupRecommendation> { it.reclaimableBytes }
                .thenBy { it.riskLevel.ordinal }
                .thenByDescending { it.fileCount }
        )
    }

    companion object {
        const val DEFAULT_OVERSIZED_THRESHOLD_BYTES = 50L * 1000L * 1000L // 50 MB (2x -> 100 MB oversized)
        const val DEFAULT_ARCHIVE_THRESHOLD_BYTES = 20L * 1000L * 1000L   // 20 MB
        private const val DEFAULT_MIN_OVERSIZED_BYTES = 25L * 1000L * 1000L
    }
}
