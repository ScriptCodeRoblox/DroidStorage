package com.droidstorage.app

import com.droidstorage.app.scanner.StreamContentHasher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

class StreamContentHasherTest {

    @Test
    fun `matches standard SHA-256 test vectors`() = runTest {
        val store = mapOf(
            "empty" to ByteArray(0),
            "abc" to "abc".toByteArray(Charsets.UTF_8)
        )
        val hasher = StreamContentHasher { uri -> store[uri]?.let(::ByteArrayInputStream) }

        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            hasher.computeFullSha256("empty")
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            hasher.computeFullSha256("abc")
        )
    }

    @Test
    fun `treats small files inside sample window as full hashes directly`() = runTest {
        val payload = ByteArray(1024) { (it % 251).toByte() }
        val hasher = StreamContentHasher { ByteArrayInputStream(payload) }

        val partial = hasher.computePartialSha256("small", payload.size.toLong(), sampleWindowBytes = 4096)
        val full = hasher.computeFullSha256("small")

        assertNotNull(partial)
        assertTrue(partial!!.isFullHash)
        assertEquals(full, partial.digestHex)
    }

    @Test
    fun `distinguishes large files whose head and tail match but middle byte differs`() = runTest {
        val window = 1024
        val size = window * 6
        val fileA = ByteArray(size) { 0x2A }
        val fileB = fileA.copyOf()
        fileB[size / 2] = 0x7F // Differ strictly in the middle outside head & tail windows

        val store = mapOf("a" to fileA, "b" to fileB)
        val hasher = StreamContentHasher(
            streamOpener = { uri -> store[uri]?.let(::ByteArrayInputStream) },
            bufferSizeBytes = 512
        )

        val partialA = hasher.computePartialSha256("a", size.toLong(), sampleWindowBytes = window)!!
        val partialB = hasher.computePartialSha256("b", size.toLong(), sampleWindowBytes = window)!!

        assertFalse(partialA.isFullHash)
        assertEquals("Expected head+tail partial collision", partialA.digestHex, partialB.digestHex)

        val fullA = hasher.computeFullSha256("a")!!
        val fullB = hasher.computeFullSha256("b")!!
        assertNotEquals("Full SHA-256 must separate middle-byte difference", fullA, fullB)
    }

    @Test
    fun `returns null gracefully when stream is missing or throws IOException`() = runTest {
        val hasher = StreamContentHasher { uri ->
            when (uri) {
                "missing" -> null
                "broken" -> object : InputStream() {
                    override fun read(): Int = throw IOException("Disk read failure")
                }
                else -> null
            }
        }

        assertNull(hasher.computeFullSha256("missing"))
        assertNull(hasher.computeFullSha256("broken"))
        assertNull(hasher.computePartialSha256("broken", 500_000L, sampleWindowBytes = 1024))
    }

    @Test
    fun `propagates coroutine cancellation during hashing`() = runTest {
        val hasher = StreamContentHasher(
            streamOpener = { ByteArrayInputStream(ByteArray(128 * 1024)) },
            bufferSizeBytes = 1024
        )
        val cancelledJob = kotlinx.coroutines.Job().apply { cancel() }
        var caughtCancellation = false
        try {
            kotlinx.coroutines.withContext(cancelledJob) {
                hasher.computeFullSha256("any")
            }
        } catch (_: CancellationException) {
            caughtCancellation = true
        }
        assertTrue("Expected CancellationException to propagate", caughtCancellation)
    }
}
