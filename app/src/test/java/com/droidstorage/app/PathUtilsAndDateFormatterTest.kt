package com.droidstorage.app

import com.droidstorage.app.util.DateTimeFormatter
import com.droidstorage.app.util.PathUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class PathUtilsAndDateFormatterTest {

    @Test
    fun `extracts lowercase extensions and ignores dotfiles without extensions`() {
        assertEquals("jpg", PathUtils.extractExtension("DCIM/Camera/IMG_42.JPG"))
        assertEquals("gz", PathUtils.extractExtension("backup.tar.gz"))
        assertEquals("", PathUtils.extractExtension(".nomedia"))
        assertEquals("", PathUtils.extractExtension("README"))
        assertEquals("", PathUtils.extractExtension("trailingdot."))
    }

    @Test
    fun `identifies hidden dotfiles and cleans relative paths`() {
        assertTrue(PathUtils.isHiddenName(".nomedia"))
        assertTrue(PathUtils.isHiddenName(".git"))
        assertFalse(PathUtils.isHiddenName("photo.png"))

        assertEquals("DCIM/Camera", PathUtils.cleanRelativePath("/DCIM/Camera/"))
        assertEquals("Shared Storage", PathUtils.cleanRelativePath("   "))
        assertEquals("Download/file.zip", PathUtils.buildDisplayPath("Download/", "file.zip"))
    }

    @Test
    fun `shortens long strings and hashes cleanly`() {
        val shortened = PathUtils.shortenMiddle("very_long_directory_name/sub/another_file_name.mp4", 20)
        assertEquals(20, shortened.length)
        assertTrue(shortened.contains("…"))
        assertEquals("ABCDEF123456", PathUtils.shortHash("abcdef1234567890", 12))
    }

    @Test
    fun `formats relative timestamps cleanly`() {
        val now = 1_750_000_000_000L
        assertEquals("Unknown", DateTimeFormatter.formatRelative(0L, now, ZoneOffset.UTC))
        assertEquals("Just now", DateTimeFormatter.formatRelative(now - 10_000L, now, ZoneOffset.UTC))
        assertEquals("1 min ago", DateTimeFormatter.formatRelative(now - 65_000L, now, ZoneOffset.UTC))
        assertEquals("15 min ago", DateTimeFormatter.formatRelative(now - 15 * 60_000L, now, ZoneOffset.UTC))
        assertEquals("3 hr ago", DateTimeFormatter.formatRelative(now - 3 * 3600_000L, now, ZoneOffset.UTC))
        assertEquals("Yesterday", DateTimeFormatter.formatRelative(now - 30 * 3600_000L, now, ZoneOffset.UTC))
        assertEquals("4 days ago", DateTimeFormatter.formatRelative(now - 4 * 86_400_000L, now, ZoneOffset.UTC))
    }
}
