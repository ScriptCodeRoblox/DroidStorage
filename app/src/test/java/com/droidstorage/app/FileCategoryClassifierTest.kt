package com.droidstorage.app

import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.util.FileCategoryClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FileCategoryClassifierTest {

    @Test
    fun `classifies media using MIME types first`() {
        assertEquals(StorageCategory.IMAGES, FileCategoryClassifier.classify("blob", "image/webp"))
        assertEquals(StorageCategory.VIDEOS, FileCategoryClassifier.classify("clip", "video/mp4; codecs=avc1"))
        assertEquals(StorageCategory.AUDIO, FileCategoryClassifier.classify("track", "audio/flac"))
        assertEquals(StorageCategory.DOCUMENTS, FileCategoryClassifier.classify("note", "text/plain; charset=utf-8"))
        assertEquals(StorageCategory.DOCUMENTS, FileCategoryClassifier.classify("doc", "application/pdf"))
        assertEquals(StorageCategory.ARCHIVES, FileCategoryClassifier.classify("bundle", "application/zip"))
    }

    @Test
    fun `falls back to file extension when MIME is absent or generic`() {
        assertEquals(StorageCategory.IMAGES, FileCategoryClassifier.classify("IMG_001.HEIC", "application/octet-stream"))
        assertEquals(StorageCategory.VIDEOS, FileCategoryClassifier.classify("recording.MKV", null))
        assertEquals(StorageCategory.AUDIO, FileCategoryClassifier.classify("podcast.opus", null))
        assertEquals(StorageCategory.DOCUMENTS, FileCategoryClassifier.classify("report.docx", null))
        assertEquals(StorageCategory.ARCHIVES, FileCategoryClassifier.classify("backup.7z", null))
        assertEquals(StorageCategory.ARCHIVES, FileCategoryClassifier.classify("sources.tar.gz", "application/octet-stream"))
        assertEquals(StorageCategory.OTHER, FileCategoryClassifier.classify("app-release.apk", "application/vnd.android.package-archive"))
        assertEquals(StorageCategory.OTHER, FileCategoryClassifier.classify("firmware.bin", null))
    }

    @Test
    fun `detects installers temporary files and logs accurately`() {
        assertTrue(FileCategoryClassifier.isInstallerPackage("DroidStorage.apk"))
        assertTrue(FileCategoryClassifier.isInstallerPackage("bundle.xapk"))
        assertTrue(FileCategoryClassifier.isInstallerPackage("download", "application/vnd.android.package-archive"))
        assertFalse(FileCategoryClassifier.isInstallerPackage("archive.zip"))

        assertTrue(FileCategoryClassifier.isTemporaryOrBackupFile("export.tmp"))
        assertTrue(FileCategoryClassifier.isTemporaryOrBackupFile("movie.crdownload"))
        assertTrue(FileCategoryClassifier.isTemporaryOrBackupFile("config.bak"))
        assertTrue(FileCategoryClassifier.isTemporaryOrBackupFile("Thumbs.db"))
        assertTrue(FileCategoryClassifier.isTemporaryOrBackupFile("notes.txt~"))
        assertFalse(FileCategoryClassifier.isTemporaryOrBackupFile("vacation.jpg"))

        assertTrue(FileCategoryClassifier.isLogFile("crash_2026.log"))
        assertFalse(FileCategoryClassifier.isLogFile("catalog.json"))
    }

    @Test
    fun `formats readable uppercase format labels`() {
        assertEquals("TAR.GZ", FileCategoryClassifier.formatLabel("archive.tar.gz"))
        assertEquals("MP4", FileCategoryClassifier.formatLabel("gameplay.mp4"))
        assertEquals("PDF", FileCategoryClassifier.formatLabel("noext", "application/pdf"))
        assertEquals("FILE", FileCategoryClassifier.formatLabel("noext", "application/octet-stream"))
    }
}
