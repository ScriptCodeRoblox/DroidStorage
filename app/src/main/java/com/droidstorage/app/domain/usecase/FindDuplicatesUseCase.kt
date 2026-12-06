package com.droidstorage.app.domain.usecase

import com.droidstorage.app.domain.model.DuplicateGroup
import com.droidstorage.app.domain.model.DuplicateScanSummary
import com.droidstorage.app.domain.model.HashVerificationMode
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.scanner.ContentHasher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Multi-stage exact duplicate file detector:
 * 1. Filters files by [minSizeBytes] (> 0) and deduplicates identical URIs/paths across providers.
 * 2. Groups by exact byte size — unique sizes require zero disk I/O.
 * 3. In [HashVerificationMode.FAST_TWO_STAGE], fingerprints head+tail sample windows first
 *    (automatically treating small files as full hashes to avoid double reads), then confirms
 *    multi-file matches using full streaming SHA-256.
 * 4. In [HashVerificationMode.STRICT_FULL], hashes all same-size candidates with full SHA-256.
 *
 * Groups are guaranteed to contain >= 2 distinct files with identical size and SHA-256 digest.
 */
class FindDuplicatesUseCase(
    private val contentHasher: ContentHasher
) {
    suspend operator fun invoke(
        files: List<ScannedFile>,
        minSizeBytes: Long = 1L,
        mode: HashVerificationMode = HashVerificationMode.FAST_TWO_STAGE,
        onProgress: (processed: Int, total: Int, detail: String) -> Unit = { _, _, _ -> }
    ): DuplicateScanSummary {
        val effectiveMin = minSizeBytes.coerceAtLeast(1L)

        // Ensure overlapping MediaStore + SAF entries for the exact same file are never self-flagged
        val distinctFiles = deduplicateEntries(files)
            .filter { it.sizeBytes >= effectiveMin }

        val sizeGroups = distinctFiles
            .groupBy { it.sizeBytes }
            .values
            .filter { it.size >= 2 }
            // Process largest wasted-space potential first for responsive feedback
            .sortedByDescending { group -> group.first().sizeBytes * (group.size - 1) }

        if (sizeGroups.isEmpty()) {
            return DuplicateScanSummary.EMPTY
        }

        val totalCandidates = sizeGroups.sumOf { it.size }
        var processedCount = 0
        var partialHashCount = 0
        var fullHashCount = 0
        var unreadableCount = 0

        val confirmedGroups = mutableListOf<DuplicateGroup>()

        for (sizeBucket in sizeGroups) {
            currentCoroutineContext().ensureActive()
            val fileSize = sizeBucket.first().sizeBytes

            when (mode) {
                HashVerificationMode.STRICT_FULL -> {
                    val fullMap = LinkedHashMap<String, MutableList<ScannedFile>>()
                    for (file in sizeBucket) {
                        currentCoroutineContext().ensureActive()
                        processedCount++
                        if (shouldReportProgress(processedCount, totalCandidates)) {
                            onProgress(processedCount, totalCandidates, "SHA-256: ${file.name}")
                        }
                        val hash = contentHasher.computeFullSha256(file.uri)
                        if (hash == null) {
                            unreadableCount++
                        } else {
                            fullHashCount++
                            fullMap.getOrPut(hash) { mutableListOf() }.add(file)
                        }
                    }
                    appendConfirmedGroups(confirmedGroups, fullMap, fileSize)
                }

                HashVerificationMode.FAST_TWO_STAGE -> {
                    val alreadyFullMap = LinkedHashMap<String, MutableList<ScannedFile>>()
                    val partialMap = LinkedHashMap<String, MutableList<ScannedFile>>()

                    for (file in sizeBucket) {
                        currentCoroutineContext().ensureActive()
                        processedCount++
                        if (shouldReportProgress(processedCount, totalCandidates)) {
                            onProgress(processedCount, totalCandidates, "Fingerprinting: ${file.name}")
                        }
                        val partial = contentHasher.computePartialSha256(file.uri, file.sizeBytes)
                        if (partial == null) {
                            unreadableCount++
                        } else if (partial.isFullHash) {
                            fullHashCount++
                            alreadyFullMap.getOrPut(partial.digestHex) { mutableListOf() }.add(file)
                        } else {
                            partialHashCount++
                            partialMap.getOrPut(partial.digestHex) { mutableListOf() }.add(file)
                        }
                    }

                    appendConfirmedGroups(confirmedGroups, alreadyFullMap, fileSize)

                    // Only run full SHA-256 on partial buckets that still have >= 2 candidates
                    val fullVerifyBuckets = partialMap.values.filter { it.size >= 2 }
                    for (bucket in fullVerifyBuckets) {
                        val fullMap = LinkedHashMap<String, MutableList<ScannedFile>>()
                        for (file in bucket) {
                            currentCoroutineContext().ensureActive()
                            onProgress(processedCount, totalCandidates, "Verifying SHA-256: ${file.name}")
                            val fullHash = contentHasher.computeFullSha256(file.uri)
                            if (fullHash == null) {
                                unreadableCount++
                            } else {
                                fullHashCount++
                                fullMap.getOrPut(fullHash) { mutableListOf() }.add(file)
                            }
                        }
                        appendConfirmedGroups(confirmedGroups, fullMap, fileSize)
                    }
                }
            }
        }

        val sortedGroups = confirmedGroups.sortedWith(
            compareByDescending<DuplicateGroup> { it.reclaimableBytes }
                .thenByDescending { it.fileSizeBytes }
                .thenBy { it.sha256 }
        )

        return DuplicateScanSummary(
            groups = sortedGroups,
            candidatesEvaluated = totalCandidates,
            filesHashedPartial = partialHashCount,
            filesHashedFull = fullHashCount,
            unreadableFilesSkipped = unreadableCount
        )
    }

    private fun appendConfirmedGroups(
        destination: MutableList<DuplicateGroup>,
        hashMap: Map<String, List<ScannedFile>>,
        fileSize: Long
    ) {
        for ((digest, matchingFiles) in hashMap) {
            if (matchingFiles.size >= 2) {
                destination.add(
                    DuplicateGroup(
                        sha256 = digest,
                        fileSizeBytes = fileSize,
                        files = matchingFiles.sortedWith(
                            compareBy<ScannedFile> { it.lastModifiedMillis }
                                .thenBy { it.displayPath.lowercase() }
                        )
                    )
                )
            }
        }
    }

    private fun deduplicateEntries(files: List<ScannedFile>): List<ScannedFile> {
        val seenUris = HashSet<String>(files.size)
        val seenPathKeys = HashSet<String>(files.size)
        val unique = ArrayList<ScannedFile>(files.size)
        for (file in files) {
            if (seenUris.add(file.uri) && seenPathKeys.add(file.dedupKey)) {
                unique.add(file)
            }
        }
        return unique
    }

    private fun shouldReportProgress(processed: Int, total: Int): Boolean {
        if (total <= 25) return true
        return processed == 1 || processed == total || processed % 10 == 0
    }
}
