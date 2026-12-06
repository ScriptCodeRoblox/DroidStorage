package com.droidstorage.app

import com.droidstorage.app.domain.model.FileSource
import com.droidstorage.app.domain.model.HashVerificationMode
import com.droidstorage.app.domain.usecase.FindDuplicatesUseCase
import com.droidstorage.app.scanner.ContentHasher
import com.droidstorage.app.scanner.PartialHashResult
import com.droidstorage.app.scanner.StreamContentHasher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class FindDuplicatesUseCaseTest {

    @Test
    fun `skips unique file sizes with zero hashing calls`() = runTest {
        var partialCalls = 0
        var fullCalls = 0
        val spyHasher = object : ContentHasher {
            override suspend fun computePartialSha256(
                uri: String,
                expectedSizeBytes: Long,
                sampleWindowBytes: Int
            ): PartialHashResult? {
                partialCalls++
                return null
            }

            override suspend fun computeFullSha256(uri: String): String? {
                fullCalls++
                return null
            }
        }

        val useCase = FindDuplicatesUseCase(spyHasher)
        val files = (1..20).map { i ->
            TestFixtures.sampleFile(id = "u$i", name = "file_$i.bin", sizeBytes = i * 10_000L)
        }

        val summary = useCase(files, minSizeBytes = 100L)
        assertTrue(summary.groups.isEmpty())
        assertEquals(0, partialCalls)
        assertEquals(0, fullCalls)
        assertEquals(0, summary.candidatesEvaluated)
    }

    @Test
    fun `two-stage mode avoids full hash when partial hashes differ and verifies when equal`() = runTest {
        val window = ContentHasher.DEFAULT_SAMPLE_WINDOW_BYTES
        val bigSize = window * 4L
        val payloadA = ByteArray(bigSize.toInt()) { 0x11 }
        val payloadACopy = payloadA.copyOf()
        val payloadMiddleDiff = payloadA.copyOf().also { it[it.size / 2] = 0x55 }
        val payloadHeadDiff = payloadA.copyOf().also { it[0] = 0x99.toByte() }

        val bytesByUri = mapOf(
            "uri://a1" to payloadA,
            "uri://a2" to payloadACopy,
            "uri://mid" to payloadMiddleDiff,
            "uri://head" to payloadHeadDiff
        )
        val realHasher = StreamContentHasher { uri -> bytesByUri[uri]?.let(::ByteArrayInputStream) }
        val fullHashedUris = mutableSetOf<String>()
        val countingHasher = object : ContentHasher {
            override suspend fun computePartialSha256(
                uri: String,
                expectedSizeBytes: Long,
                sampleWindowBytes: Int
            ): PartialHashResult? = realHasher.computePartialSha256(uri, expectedSizeBytes, sampleWindowBytes)

            override suspend fun computeFullSha256(uri: String): String? {
                fullHashedUris.add(uri)
                return realHasher.computeFullSha256(uri)
            }
        }

        val files = listOf(
            TestFixtures.sampleFile(id = "a1", uri = "uri://a1", name = "vid_a.mp4", relativeFolder = "DCIM", sizeBytes = bigSize),
            TestFixtures.sampleFile(id = "a2", uri = "uri://a2", name = "vid_a_copy.mp4", relativeFolder = "Download", sizeBytes = bigSize),
            TestFixtures.sampleFile(id = "mid", uri = "uri://mid", name = "vid_mid.mp4", relativeFolder = "Movies", sizeBytes = bigSize),
            TestFixtures.sampleFile(id = "head", uri = "uri://head", name = "vid_head.mp4", relativeFolder = "Movies", sizeBytes = bigSize)
        )

        val summary = FindDuplicatesUseCase(countingHasher)(
            files = files,
            minSizeBytes = 1024L,
            mode = HashVerificationMode.FAST_TWO_STAGE
        )

        assertEquals(1, summary.groups.size)
        val group = summary.groups.single()
        assertEquals(setOf("uri://a1", "uri://a2"), group.files.map { it.uri }.toSet())
        assertEquals(bigSize, group.reclaimableBytes)
        // head-diff file MUST have been eliminated in stage 1 without reading the entire file
        assertTrue("Expected uri://head to skip full hash", "uri://head" !in fullHashedUris)
        // mid-diff collided on head+tail so it was properly full-hashed and rejected
        assertTrue("Expected uri://mid to be verified via full hash", "uri://mid" in fullHashedUris)
    }

    @Test
    fun `never flags the exact same file path across MediaStore and SAF as a duplicate of itself`() = runTest {
        val data = "identical-content-bytes".toByteArray()
        val hasher = StreamContentHasher { ByteArrayInputStream(data) }

        val mediaEntry = TestFixtures.sampleFile(
            id = "ms1",
            uri = "content://media/external/images/media/42",
            name = "photo.jpg",
            relativeFolder = "DCIM/Camera",
            sizeBytes = data.size.toLong(),
            source = FileSource.MEDIA_STORE
        )
        val safSameEntry = TestFixtures.sampleFile(
            id = "saf1",
            uri = "content://com.android.externalstorage.documents/tree/primary%3ADCIM/document/42",
            name = "photo.jpg",
            relativeFolder = "DCIM/Camera",
            sizeBytes = data.size.toLong(),
            source = FileSource.SAF_TREE
        )

        val summary = FindDuplicatesUseCase(hasher)(listOf(mediaEntry, safSameEntry), minSizeBytes = 1L)
        assertTrue("Overlapping provider entry must not produce a self-duplicate", summary.groups.isEmpty())
    }

    @Test
    fun `handles strict full mode and sorts groups descending by reclaimable space`() = runTest {
        val small = ByteArray(2_000) { 1 }
        val medium = ByteArray(50_000) { 2 }
        val store = mapOf(
            "s1" to small, "s2" to small, "s3" to small,
            "m1" to medium, "m2" to medium
        )
        val hasher = StreamContentHasher { uri -> store[uri]?.let(::ByteArrayInputStream) }
        val files = listOf(
            TestFixtures.sampleFile(id = "s1", uri = "s1", name = "s1.txt", sizeBytes = 2_000L),
            TestFixtures.sampleFile(id = "s2", uri = "s2", name = "s2.txt", sizeBytes = 2_000L),
            TestFixtures.sampleFile(id = "s3", uri = "s3", name = "s3.txt", sizeBytes = 2_000L),
            TestFixtures.sampleFile(id = "m1", uri = "m1", name = "m1.zip", sizeBytes = 50_000L),
            TestFixtures.sampleFile(id = "m2", uri = "m2", name = "m2.zip", sizeBytes = 50_000L)
        )

        val summary = FindDuplicatesUseCase(hasher)(
            files = files,
            minSizeBytes = 1_000L,
            mode = HashVerificationMode.STRICT_FULL
        )

        assertEquals(2, summary.groups.size)
        assertEquals(50_000L, summary.groups[0].reclaimableBytes)
        assertEquals(4_000L, summary.groups[1].reclaimableBytes)
        assertEquals(54_000L, summary.totalWastedBytes)
        assertEquals(3, summary.totalDuplicateFiles)
    }

    @Test
    fun `handles large file collection of 10000 items efficiently`() = runTest {
        val dupPayload = "duplicate-payload-for-perf-test".toByteArray()
        val hasher = StreamContentHasher { ByteArrayInputStream(dupPayload) }

        // 9,990 unique sizes + 5 pairs of duplicates
        val files = ArrayList<com.droidstorage.app.domain.model.ScannedFile>(10_000)
        for (i in 1..9_990) {
            files.add(
                TestFixtures.sampleFile(
                    id = "perf_$i",
                    uri = "uri://perf/$i",
                    name = "item_$i.dat",
                    sizeBytes = 10_000L + i
                )
            )
        }
        for (g in 1..5) {
            val size = 500_000L + g * 100L
            files.add(TestFixtures.sampleFile(id = "da_$g", uri = "uri://dup/a$g", name = "a$g.bin", sizeBytes = size))
            files.add(TestFixtures.sampleFile(id = "db_$g", uri = "uri://dup/b$g", name = "b$g.bin", sizeBytes = size))
        }

        val startMs = System.currentTimeMillis()
        val summary = FindDuplicatesUseCase(hasher)(files, minSizeBytes = 1000L)
        val elapsedMs = System.currentTimeMillis() - startMs

        assertEquals(5, summary.groups.size)
        assertEquals(10, summary.candidatesEvaluated)
        assertTrue("Expected fast processing (<5000ms), took ${elapsedMs}ms", elapsedMs < 5_000L)
    }
}
