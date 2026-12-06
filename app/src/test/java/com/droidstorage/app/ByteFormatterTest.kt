package com.droidstorage.app

import com.droidstorage.app.util.ByteFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class ByteFormatterTest {

    @Test
    fun `formats zero and clamps negative byte sizes`() {
        assertEquals("0 B", ByteFormatter.format(0L))
        assertEquals("0 B", ByteFormatter.format(-4096L))
        assertEquals("512 B", ByteFormatter.format(512L))
    }

    @Test
    fun `formats decimal SI units accurately`() {
        assertEquals("1.00 KB", ByteFormatter.format(1_000L, binary = false))
        assertEquals("25.0 MB", ByteFormatter.format(25_000_000L, binary = false))
        assertEquals("128 GB", ByteFormatter.format(128_000_000_000L, binary = false))
        assertEquals("1.50 TB", ByteFormatter.format(1_500_000_000_000L, binary = false))
    }

    @Test
    fun `formats binary IEC units accurately`() {
        assertEquals("1023 B", ByteFormatter.format(1023L, binary = true))
        assertEquals("1.00 KiB", ByteFormatter.format(1024L, binary = true))
        assertEquals("1.00 MiB", ByteFormatter.format(1024L * 1024L, binary = true))
        assertEquals("2.50 GiB", ByteFormatter.format((2.5 * 1024 * 1024 * 1024).toLong(), binary = true))
    }

    @Test
    fun `formats exact byte counts with thousands separators`() {
        assertEquals("12,482,104 bytes", ByteFormatter.formatExactBytes(12_482_104L))
        assertEquals("0 bytes", ByteFormatter.formatExactBytes(-10L))
    }

    @Test
    fun `formats percentages safely across edge cases`() {
        assertEquals("0%", ByteFormatter.formatPercentage(0L, 100L))
        assertEquals("0%", ByteFormatter.formatPercentage(50L, 0L))
        assertEquals("<0.1%", ByteFormatter.formatPercentage(1L, 100_000L))
        assertEquals("4.5%", ByteFormatter.formatPercentage(45L, 1000L))
        assertEquals("62%", ByteFormatter.formatPercentage(62L, 100L))
        assertEquals("100%", ByteFormatter.formatPercentage(150L, 100L))
    }

    @Test
    fun `computes bounded ratio`() {
        assertEquals(0f, ByteFormatter.ratio(10L, 0L), 0.0001f)
        assertEquals(0.25f, ByteFormatter.ratio(25L, 100L), 0.0001f)
        assertEquals(1f, ByteFormatter.ratio(200L, 100L), 0.0001f)
    }
}
