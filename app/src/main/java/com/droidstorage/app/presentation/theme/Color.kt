package com.droidstorage.app.presentation.theme

import androidx.compose.ui.graphics.Color
import com.droidstorage.app.domain.model.RiskLevel
import com.droidstorage.app.domain.model.StorageCategory

object DroidColors {
    // Charcoal & dark graphite elevation ramp
    val ObsidianBg = Color(0xFF090C12)
    val SurfaceBase = Color(0xFF0E131D)
    val SurfaceCard = Color(0xFF131A27)
    val SurfaceElevated = Color(0xFF1A2334)
    val SurfaceBright = Color(0xFF222E44)
    val BorderSubtle = Color(0xFF233046)
    val BorderAccent = Color(0x5500E5FF)

    // Core futuristic accents
    val CyanPrimary = Color(0xFF00E5FF)
    val CyanSoft = Color(0xFF40EAFF)
    val CyanDim = Color(0xFF0097A7)
    val CyanContainer = Color(0xFF092A35)

    val ElectricBlue = Color(0xFF2979FF)
    val ElectricBlueSoft = Color(0xFF5C9CFF)
    val ElectricBlueContainer = Color(0xFF0E234A)

    val NeonMint = Color(0xFF1DE9B6)
    val VioletPulse = Color(0xFF8B5CF6)
    val AmberGlow = Color(0xFFFFB300)
    val CoralDanger = Color(0xFFFF5252)
    val DangerContainer = Color(0xFF3A1319)

    // Typography ramp
    val TextPrimary = Color(0xFFEAF2FF)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    // Category telemetry colors
    val CategoryImages = Color(0xFF00E5FF)
    val CategoryVideos = Color(0xFF2979FF)
    val CategoryAudio = Color(0xFF8B5CF6)
    val CategoryDocuments = Color(0xFF1DE9B6)
    val CategoryArchives = Color(0xFFFFB300)
    val CategoryOther = Color(0xFF64748B)
    val CategorySystem = Color(0xFF2E3B52)
    val TrackFree = Color(0xFF192231)

    // Risk palette
    val RiskLow = Color(0xFF10B981)
    val RiskMedium = Color(0xFFF59E0B)
    val RiskHigh = Color(0xFFFF5252)
}

fun StorageCategory.accentColor(): Color = when (this) {
    StorageCategory.IMAGES -> DroidColors.CategoryImages
    StorageCategory.VIDEOS -> DroidColors.CategoryVideos
    StorageCategory.AUDIO -> DroidColors.CategoryAudio
    StorageCategory.DOCUMENTS -> DroidColors.CategoryDocuments
    StorageCategory.ARCHIVES -> DroidColors.CategoryArchives
    StorageCategory.OTHER -> DroidColors.CategoryOther
}

fun RiskLevel.accentColor(): Color = when (this) {
    RiskLevel.LOW -> DroidColors.RiskLow
    RiskLevel.MEDIUM -> DroidColors.RiskMedium
    RiskLevel.HIGH -> DroidColors.RiskHigh
}
