package com.droidstorage.app.scanner

import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.CategoryBreakdown
import com.droidstorage.app.domain.model.SafFolderInfo
import com.droidstorage.app.domain.model.ScanPhase
import com.droidstorage.app.domain.model.ScanProgress
import com.droidstorage.app.domain.model.ScanSnapshot
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.domain.model.StorageOverview
import com.droidstorage.app.domain.usecase.BuildCleanupRecommendationsUseCase
import com.droidstorage.app.domain.usecase.FindDuplicatesUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Pure coroutine interfaces for pluggable scan providers so [StorageScanCoordinator]
 * can be thoroughly exercised in JVM unit tests.
 */
fun interface DeviceStatsReader {
    suspend fun readOverview(): StorageOverview
}

fun interface MediaStoreScanner {
    suspend fun scan(
        includeHidden: Boolean,
        onDiscovered: (count: Int, detail: String) -> Unit
    ): List<ScannedFile>
}

fun interface SafTreeScanner {
    suspend fun scanFolder(
        folder: SafFolderInfo,
        includeHidden: Boolean,
        onDiscovered: (count: Int, detail: String) -> Unit
    ): List<ScannedFile>
}

/**
 * Coordinates the complete multi-phase storage scan pipeline:
 * 1. Device storage telemetry (StatFs / volumes)
 * 2. MediaStore shared collection indexing (when runtime permission is granted)
 * 3. Persisted Storage Access Framework (SAF) folder tree scanning
 * 4. Cross-source deduplication & category breakdown aggregation
 * 5. Multi-stage SHA-256 duplicate detection
 * 6. Conservative Safe Cleanup recommendation generation
 *
 * Individual source failures are recorded as warnings instead of crashing the whole scan.
 * Cooperative cancellation via coroutine context ensures immediate interruption on user cancel.
 */
class StorageScanCoordinator(
    private val statsReader: DeviceStatsReader,
    private val mediaStoreScanner: MediaStoreScanner,
    private val safTreeScanner: SafTreeScanner,
    private val findDuplicatesUseCase: FindDuplicatesUseCase,
    private val buildRecommendationsUseCase: BuildCleanupRecommendationsUseCase,
    private val clockMillis: () -> Long = { System.currentTimeMillis() }
) {
    suspend fun executeScan(
        includeMediaStore: Boolean,
        safFolders: List<SafFolderInfo>,
        settings: AppSettings,
        onProgress: (ScanProgress) -> Unit
    ): ScanSnapshot {
        val startedAt = clockMillis()
        val warnings = mutableListOf<String>()

        // Phase 1: Device storage telemetry
        currentCoroutineContext().ensureActive()
        onProgress(
            ScanProgress(
                phase = ScanPhase.READING_STATS,
                fraction = 0.05f,
                detail = "Querying storage volumes..."
            )
        )
        val rawOverview = try {
            statsReader.readOverview()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            warnings.add("Could not read complete volume stats: ${t.message ?: "unknown error"}")
            StorageOverview.EMPTY
        }

        val collectedFiles = ArrayList<ScannedFile>(512)
        val seenUris = HashSet<String>(512)
        val seenPathKeys = HashSet<String>(512)

        fun addUnique(items: List<ScannedFile>) {
            for (item in items) {
                if (seenUris.add(item.uri) && seenPathKeys.add(item.dedupKey)) {
                    collectedFiles.add(item)
                }
            }
        }

        // Phase 2: MediaStore scan
        currentCoroutineContext().ensureActive()
        var mediaStoreScannedSuccessfully = false
        if (includeMediaStore) {
            onProgress(
                ScanProgress(
                    phase = ScanPhase.SCANNING_MEDIA_STORE,
                    fraction = 0.15f,
                    filesDiscovered = collectedFiles.size,
                    detail = "Querying shared images, video, audio & files..."
                )
            )
            try {
                val mediaFiles = mediaStoreScanner.scan(settings.showHiddenFiles) { count, detail ->
                    onProgress(
                        ScanProgress(
                            phase = ScanPhase.SCANNING_MEDIA_STORE,
                            fraction = (0.15f + (count.coerceAtMost(5000) / 5000f) * 0.25f),
                            filesDiscovered = count,
                            detail = detail
                        )
                    )
                }
                addUnique(mediaFiles)
                mediaStoreScannedSuccessfully = true
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                warnings.add("MediaStore scan incomplete: ${t.message ?: "access denied"}")
            }
        }

        // Phase 3: Granted SAF folders scan
        currentCoroutineContext().ensureActive()
        var safScannedCount = 0
        val readableFolders = safFolders.filter { it.canRead }
        if (readableFolders.isNotEmpty()) {
            val baseFraction = 0.42f
            val spanFraction = 0.22f
            readableFolders.forEachIndexed { index, folder ->
                currentCoroutineContext().ensureActive()
                val folderFraction = baseFraction + (index.toFloat() / readableFolders.size) * spanFraction
                onProgress(
                    ScanProgress(
                        phase = ScanPhase.SCANNING_SAF_FOLDERS,
                        fraction = folderFraction,
                        filesDiscovered = collectedFiles.size,
                        detail = "Scanning folder: ${folder.displayName}"
                    )
                )
                try {
                    val safFiles = safTreeScanner.scanFolder(
                        folder = folder,
                        includeHidden = settings.showHiddenFiles
                    ) { count, detail ->
                        onProgress(
                            ScanProgress(
                                phase = ScanPhase.SCANNING_SAF_FOLDERS,
                                fraction = folderFraction,
                                filesDiscovered = collectedFiles.size + count,
                                detail = "${folder.displayName}: $detail"
                            )
                        )
                    }
                    addUnique(safFiles)
                    safScannedCount++
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    warnings.add("Skipped folder '${folder.displayName}': ${t.message ?: "unreadable"}")
                }
            }
        }

        // Phase 4: Duplicate detection via multi-stage SHA-256
        currentCoroutineContext().ensureActive()
        onProgress(
            ScanProgress(
                phase = ScanPhase.DETECTING_DUPLICATES,
                fraction = 0.66f,
                filesDiscovered = collectedFiles.size,
                detail = "Grouping ${collectedFiles.size} files by byte size..."
            )
        )
        val duplicateSummary = findDuplicatesUseCase(
            files = collectedFiles,
            minSizeBytes = settings.minDuplicateSizeBytes,
            mode = settings.hashVerificationMode
        ) { processed, total, detail ->
            val ratio = if (total > 0) processed.toFloat() / total.toFloat() else 1f
            onProgress(
                ScanProgress(
                    phase = ScanPhase.DETECTING_DUPLICATES,
                    fraction = 0.66f + (ratio * 0.24f),
                    filesDiscovered = collectedFiles.size,
                    filesHashed = processed,
                    totalHashCandidates = total,
                    detail = detail
                )
            )
        }

        if (duplicateSummary.unreadableFilesSkipped > 0) {
            warnings.add(
                "${duplicateSummary.unreadableFilesSkipped} file(s) could not be opened for SHA-256 hashing and were skipped."
            )
        }

        // Phase 5: Category breakdown & safe cleanup recommendations
        currentCoroutineContext().ensureActive()
        onProgress(
            ScanProgress(
                phase = ScanPhase.BUILDING_RECOMMENDATIONS,
                fraction = 0.93f,
                filesDiscovered = collectedFiles.size,
                filesHashed = duplicateSummary.filesHashedPartial + duplicateSummary.filesHashedFull,
                totalHashCandidates = duplicateSummary.candidatesEvaluated,
                detail = "Compiling category chart and cleanup insights..."
            )
        )

        val categories = buildCategoryBreakdowns(collectedFiles)
        val indexedBytes = collectedFiles.sumOf { it.sizeBytes }
        val finalOverview = rawOverview.copy(
            indexedBytes = indexedBytes,
            indexedFileCount = collectedFiles.size
        )

        val recommendations = buildRecommendationsUseCase(
            files = collectedFiles,
            duplicates = duplicateSummary,
            largeFileThresholdBytes = settings.largeFileThresholdBytes
        )

        val finishedAt = clockMillis()
        onProgress(
            ScanProgress(
                phase = ScanPhase.COMPLETED,
                fraction = 1f,
                filesDiscovered = collectedFiles.size,
                filesHashed = duplicateSummary.filesHashedPartial + duplicateSummary.filesHashedFull,
                totalHashCandidates = duplicateSummary.candidatesEvaluated,
                detail = "Indexed ${collectedFiles.size} accessible files"
            )
        )

        return ScanSnapshot(
            overview = finalOverview,
            categories = categories,
            files = collectedFiles,
            duplicates = duplicateSummary,
            recommendations = recommendations,
            scannedAtMillis = finishedAt,
            durationMillis = (finishedAt - startedAt).coerceAtLeast(0L),
            warnings = warnings,
            includedMediaStore = mediaStoreScannedSuccessfully,
            safFoldersScanned = safScannedCount
        )
    }

    companion object {
        fun buildCategoryBreakdowns(files: List<ScannedFile>): List<CategoryBreakdown> {
            val grouped = files.groupBy { it.category }
            return StorageCategory.entries.map { category ->
                val items = grouped[category].orEmpty()
                CategoryBreakdown(
                    category = category,
                    totalBytes = items.sumOf { it.sizeBytes },
                    fileCount = items.size
                )
            }
        }
    }
}
