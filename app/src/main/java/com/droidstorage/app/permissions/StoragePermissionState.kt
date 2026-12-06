package com.droidstorage.app.permissions

/**
 * Represents the user's current media read permission status across Android 10–16 (API 29–36).
 * Note: Storage Access Framework (SAF) folder grants are tracked separately and work even when
 * runtime MediaStore permissions are denied.
 */
data class StoragePermissionState(
    val sdkInt: Int,
    val hasLegacyReadStorage: Boolean = false,
    val hasImagesAccess: Boolean = false,
    val hasVideoAccess: Boolean = false,
    val hasAudioAccess: Boolean = false,
    val hasPartialVisualAccess: Boolean = false,
    val userDeniedPreviously: Boolean = false
) {
    /** True if full access to all shared media types is granted for this Android version. */
    val isFullMediaGranted: Boolean
        get() = if (sdkInt >= 33) {
            hasImagesAccess && hasVideoAccess && hasAudioAccess
        } else {
            hasLegacyReadStorage
        }

    /** True if at least one MediaStore collection can be scanned. */
    val hasAnyMediaAccess: Boolean
        get() = if (sdkInt >= 33) {
            hasImagesAccess || hasVideoAccess || hasAudioAccess || hasPartialVisualAccess
        } else {
            hasLegacyReadStorage
        }

    /** True on Android 14+ when user picked "Select photos and videos" instead of "Allow all". */
    val isSelectedPhotosOnly: Boolean
        get() = sdkInt >= 34 &&
            hasPartialVisualAccess &&
            !hasImagesAccess &&
            !hasVideoAccess

    val statusLabel: String
        get() = when {
            isFullMediaGranted -> "Full Media Access"
            isSelectedPhotosOnly && hasAudioAccess -> "Selected Visuals + Audio"
            isSelectedPhotosOnly -> "Selected Visuals Only"
            hasAnyMediaAccess -> "Partial Media Access"
            else -> "Media Access Not Granted"
        }

    val statusSummary: String
        get() = when {
            isFullMediaGranted ->
                "Shared images, videos, and audio are accessible via Android MediaStore."
            isSelectedPhotosOnly ->
                "Only the photos and videos you selected are visible. Grant full media access or attach folders via SAF for deeper analysis."
            hasAnyMediaAccess ->
                "Some media categories are enabled. You can enable remaining categories or grant individual folders via SAF."
            else ->
                "Grant media permissions to scan shared photos, videos, and audio, or pick specific folders using the Storage Access Framework."
        }
}

data class PermissionExplanation(
    val permissionName: String,
    val title: String,
    val reason: String,
    val minApi: Int,
    val maxApi: Int?,
    val isGranted: Boolean
)
