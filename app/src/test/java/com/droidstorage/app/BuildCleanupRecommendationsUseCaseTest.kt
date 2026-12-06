package com.droidstorage.app

import com.droidstorage.app.domain.model.CleanupType
import com.droidstorage.app.domain.model.DuplicateGroup
import com.droidstorage.app.domain.model.DuplicateScanSummary
import com.droidstorage.app.domain.model.RiskLevel
import com.droidstorage.app.domain.usecase.BuildCleanupRecommendationsUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildCleanupRecommendationsUseCaseTest {

    private val useCase = BuildCleanupRecommendationsUseCase()

    @Test
    fun `builds categorized cleanup insights with risk labels and preserves original duplicate`() {
        val dupOriginal = TestFixtures.sampleFile(id = "d1", name = "clip.mp4", sizeBytes = 40_000_000L, lastModifiedMillis = 100L)
        val dupCopy = TestFixtures.sampleFile(id = "d2", name = "clip_copy.mp4", sizeBytes = 40_000_000L, lastModifiedMillis = 200L)
        val apk = TestFixtures.sampleFile(id = "apk", name = "installer.apk", sizeBytes = 35_000_000L, mimeType = "application/vnd.android.package-archive")
        val temp = TestFixtures.sampleFile(id = "tmp", name = "partial.crdownload", sizeBytes = 8_000_000L, mimeType = "application/octet-stream")
        val log = TestFixtures.sampleFile(id = "log", name = "app.log", sizeBytes = 2_000_000L, mimeType = "text/plain")
        val emptyVisible = TestFixtures.sampleFile(id = "emp", name = "blank.txt", sizeBytes = 0L, mimeType = "text/plain")
        val emptyHidden = TestFixtures.sampleFile(id = "nomedia", name = ".nomedia", sizeBytes = 0L, mimeType = "application/octet-stream", isHidden = true)
        val archive = TestFixtures.sampleFile(id = "zip", name = "photos_backup.zip", sizeBytes = 60_000_000L, mimeType = "application/zip")
        val hugeVideo = TestFixtures.sampleFile(id = "huge", name = "concert_raw.mp4", sizeBytes = 300_000_000L, mimeType = "video/mp4")

        val duplicates = DuplicateScanSummary(
            groups = listOf(DuplicateGroup("deadbeef", 40_000_000L, listOf(dupOriginal, dupCopy))),
            candidatesEvaluated = 2,
            filesHashedPartial = 0,
            filesHashedFull = 2,
            unreadableFilesSkipped = 0
        )

        val recommendations = useCase(
            files = listOf(dupOriginal, dupCopy, apk, temp, log, emptyVisible, emptyHidden, archive, hugeVideo),
            duplicates = duplicates,
            largeFileThresholdBytes = 25_000_000L
        )

        val byType = recommendations.associateBy { it.type }
        assertEquals(7, byType.size)

        // Duplicate recommendation must ONLY propose redundant copy (never the original)
        val dupRec = byType.getValue(CleanupType.DUPLICATE_COPIES)
        assertEquals(listOf("d2"), dupRec.files.map { it.id })
        assertEquals(40_000_000L, dupRec.reclaimableBytes)
        assertEquals(RiskLevel.LOW, dupRec.riskLevel)

        // Hidden .nomedia markers must NEVER be recommended in Empty Files
        val emptyRec = byType.getValue(CleanupType.EMPTY_FILES)
        assertEquals(listOf("emp"), emptyRec.files.map { it.id })

        // Risk escalation checks
        assertEquals(RiskLevel.MEDIUM, byType.getValue(CleanupType.APK_INSTALLERS).riskLevel)
        assertEquals(RiskLevel.MEDIUM, byType.getValue(CleanupType.LARGE_ARCHIVES).riskLevel)
        assertEquals(RiskLevel.HIGH, byType.getValue(CleanupType.OVERSIZED_FILES).riskLevel)
        assertTrue(recommendations.all { it.riskNotice.isNotBlank() })
        assertFalse(byType.getValue(CleanupType.OVERSIZED_FILES).files.any { it.id == "zip" || it.id == "apk" })
    }

    @Test
    fun `returns empty recommendations for clean storage`() {
        val cleanFiles = listOf(
            TestFixtures.sampleFile(id = "p1", name = "photo.jpg", sizeBytes = 2_500_000L, mimeType = "image/jpeg"),
            TestFixtures.sampleFile(id = "doc", name = "resume.pdf", sizeBytes = 400_000L, mimeType = "application/pdf")
        )
        val recs = useCase(cleanFiles, DuplicateScanSummary.EMPTY)
        assertTrue(recs.isEmpty())
    }
}
