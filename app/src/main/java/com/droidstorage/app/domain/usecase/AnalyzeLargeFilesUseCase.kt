package com.droidstorage.app.domain.usecase

import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.SortDirection
import com.droidstorage.app.domain.model.SortOption
import com.droidstorage.app.domain.model.StorageCategory

data class LargeFileQuery(
    val minSizeBytes: Long = 0L,
    val category: StorageCategory? = null,
    val searchQuery: String = "",
    val includeHidden: Boolean = false,
    val sortOption: SortOption = SortOption.SIZE,
    val sortDirection: SortDirection = SortDirection.DESCENDING
)

data class LargeFileAnalysisResult(
    val files: List<ScannedFile>,
    val totalBytes: Long,
    val totalMatchedCount: Int
)

/**
 * Filters and sorts scanned files for the Large Files Analyzer and category drill-down views.
 */
class AnalyzeLargeFilesUseCase {

    operator fun invoke(
        files: List<ScannedFile>,
        query: LargeFileQuery
    ): LargeFileAnalysisResult {
        val trimmedSearch = query.searchQuery.trim().lowercase()
        val minBytes = query.minSizeBytes.coerceAtLeast(0L)

        val filtered = files.asSequence()
            .filter { file -> query.includeHidden || !file.isHidden }
            .filter { file -> file.sizeBytes >= minBytes }
            .filter { file -> query.category == null || file.category == query.category }
            .filter { file ->
                if (trimmedSearch.isEmpty()) {
                    true
                } else {
                    file.name.lowercase().contains(trimmedSearch) ||
                        file.displayPath.lowercase().contains(trimmedSearch) ||
                        file.formatLabel.lowercase().contains(trimmedSearch) ||
                        file.category.displayName.lowercase().contains(trimmedSearch)
                }
            }
            .toList()

        val sorted = sortFiles(filtered, query.sortOption, query.sortDirection)
        val totalSize = sorted.sumOf { it.sizeBytes }

        return LargeFileAnalysisResult(
            files = sorted,
            totalBytes = totalSize,
            totalMatchedCount = sorted.size
        )
    }

    fun sortFiles(
        files: List<ScannedFile>,
        sortOption: SortOption,
        direction: SortDirection
    ): List<ScannedFile> {
        val baseComparator: Comparator<ScannedFile> = when (sortOption) {
            SortOption.SIZE -> compareBy<ScannedFile> { it.sizeBytes }
                .thenBy { it.name.lowercase() }
            SortOption.NAME -> compareBy<ScannedFile> { it.name.lowercase() }
                .thenBy { it.displayPath.lowercase() }
            SortOption.DATE_MODIFIED -> compareBy<ScannedFile> { it.lastModifiedMillis }
                .thenBy { it.name.lowercase() }
            SortOption.TYPE -> compareBy<ScannedFile> { it.formatLabel.lowercase() }
                .thenBy { it.sizeBytes }
        }

        val finalComparator = if (direction == SortDirection.DESCENDING) {
            baseComparator.reversed()
        } else {
            baseComparator
        }
        return files.sortedWith(finalComparator)
    }
}
