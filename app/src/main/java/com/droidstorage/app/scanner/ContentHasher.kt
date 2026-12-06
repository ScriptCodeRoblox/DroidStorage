package com.droidstorage.app.scanner

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.InputStream
import java.security.MessageDigest

/**
 * Abstraction for opening byte streams and computing cryptographic hashes over file URIs.
 * Allows pure JVM testing with local files or synthetic in-memory streams.
 */
interface ContentHasher {
    /**
     * Computes a partial SHA-256 fingerprint over the head and tail windows of a file.
     * For files smaller than or equal to [sampleWindowBytes] * 2, [PartialHashResult.isFullHash]
     * is true and [PartialHashResult.digestHex] is the exact full-file SHA-256.
     */
    suspend fun computePartialSha256(
        uri: String,
        expectedSizeBytes: Long,
        sampleWindowBytes: Int = DEFAULT_SAMPLE_WINDOW_BYTES
    ): PartialHashResult?

    /**
     * Computes the full streaming SHA-256 digest of the content at [uri].
     * Returns null if the stream cannot be opened or read.
     */
    suspend fun computeFullSha256(uri: String): String?

    companion object {
        const val DEFAULT_SAMPLE_WINDOW_BYTES = 64 * 1024 // 64 KiB head + 64 KiB tail
        const val DEFAULT_BUFFER_SIZE_BYTES = 64 * 1024   // 64 KiB streaming chunk
    }
}

data class PartialHashResult(
    val digestHex: String,
    val isFullHash: Boolean
)

/**
 * Provider lambda/interface that opens an [InputStream] for a given URI string.
 */
fun interface UriStreamOpener {
    fun openInputStream(uri: String): InputStream?
}

/**
 * Memory-bounded streaming SHA-256 hasher with cooperative coroutine cancellation.
 * Reads files in fixed 64 KiB chunks so multi-gigabyte videos never cause OutOfMemoryError.
 */
class StreamContentHasher(
    private val streamOpener: UriStreamOpener,
    private val bufferSizeBytes: Int = ContentHasher.DEFAULT_BUFFER_SIZE_BYTES
) : ContentHasher {

    override suspend fun computePartialSha256(
        uri: String,
        expectedSizeBytes: Long,
        sampleWindowBytes: Int
    ): PartialHashResult? {
        require(sampleWindowBytes > 0) { "sampleWindowBytes must be positive" }

        // Small files fit inside head + tail window: read once as an exact full SHA-256
        if (expectedSizeBytes in 0L..(sampleWindowBytes.toLong() * 2L)) {
            val full = computeFullSha256(uri) ?: return null
            return PartialHashResult(digestHex = full, isFullHash = true)
        }

        return runCatching {
            val stream = streamOpener.openInputStream(uri) ?: return null
            stream.use { input ->
                val digest = MessageDigest.getInstance(SHA_256)
                val buffer = ByteArray(minOf(bufferSizeBytes, sampleWindowBytes))

                // 1. Hash the leading sample window
                var headRemaining = sampleWindowBytes
                var totalRead = 0L
                while (headRemaining > 0) {
                    currentCoroutineContext().ensureActive()
                    val toRead = minOf(buffer.size, headRemaining)
                    val read = input.read(buffer, 0, toRead)
                    if (read == -1) {
                        // File was shorter than expectedSizeBytes; we actually hashed the entire file
                        return@use PartialHashResult(
                            digestHex = digest.digest().toHexString(),
                            isFullHash = true
                        )
                    }
                    digest.update(buffer, 0, read)
                    headRemaining -= read
                    totalRead += read
                }

                // 2. Skip forward toward the trailing sample window
                val bytesToSkip = (expectedSizeBytes - totalRead - sampleWindowBytes).coerceAtLeast(0L)
                var skippedTotal = 0L
                while (skippedTotal < bytesToSkip) {
                    currentCoroutineContext().ensureActive()
                    val remainingSkip = bytesToSkip - skippedTotal
                    val skipped = input.skip(remainingSkip)
                    if (skipped > 0L) {
                        skippedTotal += skipped
                    } else {
                        // InputStream.skip() may return 0 on buffered/SAF streams; fall back to read
                        val chunk = input.read(buffer, 0, minOf(buffer.size.toLong(), remainingSkip).toInt())
                        if (chunk == -1) break
                        skippedTotal += chunk
                    }
                }

                // 3. Domain-separate size so partial digest can never be confused with a full hash
                digest.update(PARTIAL_SEPARATOR)
                digest.update(expectedSizeBytes.toString().toByteArray(Charsets.UTF_8))

                // 4. Hash the trailing window (up to sampleWindowBytes, plus any extra bytes if file grew)
                val tailBuffer = ByteArray(buffer.size)
                var tailReadTotal = 0
                while (tailReadTotal < sampleWindowBytes) {
                    currentCoroutineContext().ensureActive()
                    val toRead = minOf(tailBuffer.size, sampleWindowBytes - tailReadTotal)
                    val read = input.read(tailBuffer, 0, toRead)
                    if (read == -1) break
                    digest.update(tailBuffer, 0, read)
                    tailReadTotal += read
                }

                PartialHashResult(
                    digestHex = digest.digest().toHexString(),
                    isFullHash = false
                )
            }
        }.getOrElse { throwable ->
            if (throwable is kotlinx.coroutines.CancellationException) throw throwable
            null
        }
    }

    override suspend fun computeFullSha256(uri: String): String? {
        return runCatching {
            val stream = streamOpener.openInputStream(uri) ?: return null
            stream.use { input ->
                val digest = MessageDigest.getInstance(SHA_256)
                val buffer = ByteArray(bufferSizeBytes)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read == -1) break
                    if (read > 0) {
                        digest.update(buffer, 0, read)
                    }
                }
                digest.digest().toHexString()
            }
        }.getOrElse { throwable ->
            if (throwable is kotlinx.coroutines.CancellationException) throw throwable
            null
        }
    }

    companion object {
        private const val SHA_256 = "SHA-256"
        private val PARTIAL_SEPARATOR = byteArrayOf(0x00, 0x44, 0x53, 0x50, 0x00) // \0DSP\0
        private val HEX_CHARS = "0123456789abcdef".toCharArray()

        internal fun ByteArray.toHexString(): String {
            val result = CharArray(size * 2)
            for (i in indices) {
                val value = this[i].toInt() and 0xFF
                result[i * 2] = HEX_CHARS[value ushr 4]
                result[i * 2 + 1] = HEX_CHARS[value and 0x0F]
            }
            return String(result)
        }
    }
}
