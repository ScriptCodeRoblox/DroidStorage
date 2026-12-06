package com.droidstorage.app

import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.FileSource
import com.droidstorage.app.domain.model.SafFolderInfo
import com.droidstorage.app.domain.model.ScanPhase
import com.droidstorage.app.domain.model.ScanProgress
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.domain.usecase.BuildCleanupRecommendationsUseCase
import com.droidstorage.app.domain.usecase.FindDuplicatesUseCase
import com.droidstorage.app.scanner.StorageScanCoordinator
import com.droidstorage.app.scanner.StreamContentHasher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class StorageScanCoordinatorTest {

    @Test
    fun `executes complete multi-phase scan combining MediaStore and SAF`() = runTest {
        val sharedBytes = ByteArray(100_000) { 0x42 }
        val hasher = StreamContentHasher { ByteArrayInputStream(sharedBytes) }

        val mediaFile = TestFixtures.sampleFile(
            id = "m1", uri = "uri://media/1", name = "song.mp3",
            relativeFolder = "Music", sizeBytes = 100_000L, mimeType = "audio/mpeg"
        )
        val safDup = TestFixtures.sampleFile(
            id = "s1", uri = "uri://saf/1", name = "song_backup.mp3",
            relativeFolder = "Backups", sizeBytes = 100_000L, mimeType = "audio/mpeg",
            source = FileSource.SAF_TREE
        )
        val safDoc = TestFixtures.sampleFile(
            id = "s2", uri = "uri://saf/2", name = "spec.pdf",
            relativeFolder = "Docs", sizeBytes = 50_000L, mimeType = "application/pdf",
            source = FileSource.SAF_TREE
        )

        var fakeClock = 10_000L
        val coordinator = StorageScanCoordinator(
            statsReader = { TestFixtures.sampleOverview(totalBytes = 1_000_000L, usedBytes = 600_000L) },
            mediaStoreScanner = { _, onDiscovered ->
                onDiscovered(1, "Audio")
                listOf(mediaFile)
            },
            safTreeScanner = { _, _, onDiscovered ->
                onDiscovered(2, "Backups")
                listOf(safDup, safDoc)
            },
            findDuplicatesUseCase = FindDuplicatesUseCase(hasher),
            buildRecommendationsUseCase = BuildCleanupRecommendationsUseCase(),
            clockMillis = {
                val value = fakeClock
                fakeClock += 350L
                value
            }
        )

        val folder = SafFolderInfo("content://tree/1", "Backups", canRead = true, canWrite = true, grantedAtMillis = 1L)
        val emitted = mutableListOf<ScanProgress>()

        val snapshot = coordinator.executeScan(
            includeMediaStore = true,
            safFolders = listOf(folder),
            settings = AppSettings(minDuplicateSizeBytes = 1_000L),
            onProgress = { emitted.add(it) }
        )

        assertEquals(3, snapshot.files.size)
        assertEquals(250_000L, snapshot.overview.indexedBytes)
        assertEquals(350_000L, snapshot.overview.unindexedOrSystemBytes)
        assertEquals(1, snapshot.duplicates.groups.size)
        assertEquals(100_000L, snapshot.duplicates.totalWastedBytes)
        assertTrue(snapshot.includedMediaStore)
        assertEquals(1, snapshot.safFoldersScanned)
        assertEquals(350L, snapshot.durationMillis)
        assertTrue(snapshot.warnings.isEmpty())

        val audioCat = snapshot.categories.first { it.category == StorageCategory.AUDIO }
        assertEquals(2, audioCat.fileCount)
        assertEquals(200_000L, audioCat.totalBytes)

        assertEquals(ScanPhase.READING_STATS, emitted.first().phase)
        assertEquals(ScanPhase.COMPLETED, emitted.last().phase)
        assertEquals(1f, emitted.last().fraction, 0.001f)
    }

    @Test
    fun `continues gracefully with warning when a SAF folder fails to scan`() = runTest {
        val hasher = StreamContentHasher { ByteArrayInputStream(ByteArray(0)) }
        val coordinator = StorageScanCoordinator(
            statsReader = { TestFixtures.sampleOverview() },
            mediaStoreScanner = { _, _ -> emptyList() },
            safTreeScanner = { _, _, _ -> throw SecurityException("Provider revoked") },
            findDuplicatesUseCase = FindDuplicatesUseCase(hasher),
            buildRecommendationsUseCase = BuildCleanupRecommendationsUseCase()
        )

        val brokenFolder = SafFolderInfo("content://tree/broken", "SDCard", canRead = true, canWrite = false, grantedAtMillis = 0L)
        val snapshot = coordinator.executeScan(
            includeMediaStore = false,
            safFolders = listOf(brokenFolder),
            settings = AppSettings(),
            onProgress = {}
        )

        assertFalse(snapshot.includedMediaStore)
        assertEquals(0, snapshot.safFoldersScanned)
        assertEquals(1, snapshot.warnings.size)
        assertTrue(snapshot.warnings.first().contains("SDCard"))
    }

    @Test
    fun `cancels promptly when coroutine scope is cancelled`() = runTest {
        val cancelledJob = kotlinx.coroutines.Job().apply { cancel() }
        val coordinator = StorageScanCoordinator(
            statsReader = { TestFixtures.sampleOverview() },
            mediaStoreScanner = { _, _ -> emptyList() },
            safTreeScanner = { _, _, _ -> emptyList() },
            findDuplicatesUseCase = FindDuplicatesUseCase(StreamContentHasher { null }),
            buildRecommendationsUseCase = BuildCleanupRecommendationsUseCase()
        )

        var caughtCancellation = false
        try {
            kotlinx.coroutines.withContext(cancelledJob) {
                coordinator.executeScan(
                    includeMediaStore = true,
                    safFolders = emptyList(),
                    settings = AppSettings(),
                    onProgress = {}
                )
            }
        } catch (_: CancellationException) {
            caughtCancellation = true
        }
        assertTrue("Expected scan to stop with CancellationException", caughtCancellation)
    }
}
