package com.droidstorage.app

import com.droidstorage.app.domain.model.SortDirection
import com.droidstorage.app.domain.model.SortOption
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.domain.usecase.AnalyzeLargeFilesUseCase
import com.droidstorage.app.domain.usecase.LargeFileQuery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyzeLargeFilesUseCaseTest {

    private val useCase = AnalyzeLargeFilesUseCase()

    private val corpus = listOf(
        TestFixtures.sampleFile(id = "1", name = "gameplay_4k.mp4", relativeFolder = "Movies", sizeBytes = 420_000_000L, mimeType = "video/mp4", lastModifiedMillis = 3000L),
        TestFixtures.sampleFile(id = "2", name = "backup.tar.gz", relativeFolder = "Download", sizeBytes = 90_000_000L, mimeType = "application/gzip", lastModifiedMillis = 1000L),
        TestFixtures.sampleFile(id = "3", name = "alpha_notes.pdf", relativeFolder = "Documents", sizeBytes = 12_000_000L, mimeType = "application/pdf", lastModifiedMillis = 4000L),
        TestFixtures.sampleFile(id = "4", name = ".hidden_cache.bin", relativeFolder = "Download", sizeBytes = 150_000_000L, mimeType = "application/octet-stream", lastModifiedMillis = 2000L, isHidden = true),
        TestFixtures.sampleFile(id = "5", name = "wallpaper.png", relativeFolder = "Pictures", sizeBytes = 4_000_000L, mimeType = "image/png", lastModifiedMillis = 5000L)
    )

    @Test
    fun `filters by minimum size threshold and excludes hidden files by default`() {
        val result = useCase(
            corpus,
            LargeFileQuery(minSizeBytes = 25_000_000L, includeHidden = false)
        )
        assertEquals(listOf("1", "2"), result.files.map { it.id })
        assertEquals(510_000_000L, result.totalBytes)
        assertEquals(2, result.totalMatchedCount)
    }

    @Test
    fun `includes hidden files when toggled on`() {
        val result = useCase(
            corpus,
            LargeFileQuery(minSizeBytes = 25_000_000L, includeHidden = true)
        )
        assertEquals(listOf("1", "4", "2"), result.files.map { it.id })
    }

    @Test
    fun `filters by category and search query across name path and format`() {
        val docs = useCase(corpus, LargeFileQuery(category = StorageCategory.DOCUMENTS))
        assertEquals(listOf("3"), docs.files.map { it.id })

        val byFormat = useCase(corpus, LargeFileQuery(searchQuery = "tar.gz"))
        assertEquals(listOf("2"), byFormat.files.map { it.id })

        val byFolder = useCase(corpus, LargeFileQuery(searchQuery = "pictures"))
        assertEquals(listOf("5"), byFolder.files.map { it.id })
    }

    @Test
    fun `sorts correctly by name date and format`() {
        val byNameAsc = useCase(
            corpus,
            LargeFileQuery(sortOption = SortOption.NAME, sortDirection = SortDirection.ASCENDING)
        )
        assertEquals(listOf("3", "2", "1", "5"), byNameAsc.files.map { it.id })

        val byDateDesc = useCase(
            corpus,
            LargeFileQuery(sortOption = SortOption.DATE_MODIFIED, sortDirection = SortDirection.DESCENDING)
        )
        assertEquals(listOf("5", "3", "1", "2"), byDateDesc.files.map { it.id })
    }

    @Test
    fun `handles empty corpus cleanly`() {
        val result = useCase(emptyList(), LargeFileQuery(minSizeBytes = 1_000_000L))
        assertTrue(result.files.isEmpty())
        assertEquals(0L, result.totalBytes)
    }
}
