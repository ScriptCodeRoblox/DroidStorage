package com.droidstorage.app.permissions

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

/**
 * Pure API-level permission resolver + Android Context helpers for Scoped Storage permissions
 * across Android 10 (API 29) through Android 16 (API 36).
 */
object StoragePermissionHelper {

    const val PERM_READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
    const val PERM_READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
    const val PERM_READ_MEDIA_VIDEO = "android.permission.READ_MEDIA_VIDEO"
    const val PERM_READ_MEDIA_AUDIO = "android.permission.READ_MEDIA_AUDIO"
    const val PERM_READ_MEDIA_VISUAL_USER_SELECTED =
        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"

    /**
     * Returns the exact runtime permission strings to request on [sdkInt].
     * Pure JVM function for straightforward matrix unit testing.
     */
    fun requiredMediaPermissionsForApi(sdkInt: Int = Build.VERSION.SDK_INT): List<String> {
        return when {
            sdkInt >= 34 -> listOf(
                PERM_READ_MEDIA_IMAGES,
                PERM_READ_MEDIA_VIDEO,
                PERM_READ_MEDIA_AUDIO,
                PERM_READ_MEDIA_VISUAL_USER_SELECTED
            )
            sdkInt >= 33 -> listOf(
                PERM_READ_MEDIA_IMAGES,
                PERM_READ_MEDIA_VIDEO,
                PERM_READ_MEDIA_AUDIO
            )
            else -> listOf(PERM_READ_EXTERNAL_STORAGE)
        }
    }

    /**
     * Evaluates a [StoragePermissionState] from a permission-check predicate.
     * Pure JVM function so all Android 10..16 grant combinations are unit tested.
     */
    fun evaluateState(
        sdkInt: Int,
        userDeniedPreviously: Boolean = false,
        isGranted: (String) -> Boolean
    ): StoragePermissionState {
        return if (sdkInt >= 33) {
            StoragePermissionState(
                sdkInt = sdkInt,
                hasImagesAccess = isGranted(PERM_READ_MEDIA_IMAGES),
                hasVideoAccess = isGranted(PERM_READ_MEDIA_VIDEO),
                hasAudioAccess = isGranted(PERM_READ_MEDIA_AUDIO),
                hasPartialVisualAccess = sdkInt >= 34 &&
                    isGranted(PERM_READ_MEDIA_VISUAL_USER_SELECTED),
                userDeniedPreviously = userDeniedPreviously
            )
        } else {
            val legacy = isGranted(PERM_READ_EXTERNAL_STORAGE)
            StoragePermissionState(
                sdkInt = sdkInt,
                hasLegacyReadStorage = legacy,
                hasImagesAccess = legacy,
                hasVideoAccess = legacy,
                hasAudioAccess = legacy,
                userDeniedPreviously = userDeniedPreviously
            )
        }
    }

    fun checkState(
        context: Context,
        userDeniedPreviously: Boolean = false
    ): StoragePermissionState {
        return evaluateState(
            sdkInt = Build.VERSION.SDK_INT,
            userDeniedPreviously = userDeniedPreviously
        ) { permission ->
            ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun getRuntimePermissionsArray(): Array<String> {
        return requiredMediaPermissionsForApi(Build.VERSION.SDK_INT).toTypedArray()
    }

    fun buildExplanations(state: StoragePermissionState): List<PermissionExplanation> {
        return if (state.sdkInt >= 33) {
            buildList {
                add(
                    PermissionExplanation(
                        permissionName = PERM_READ_MEDIA_IMAGES,
                        title = "Photos & Images",
                        reason = "Index shared photos, screenshots, and images to report category usage, locate large images, and detect duplicate copies.",
                        minApi = 33,
                        maxApi = null,
                        isGranted = state.hasImagesAccess
                    )
                )
                add(
                    PermissionExplanation(
                        permissionName = PERM_READ_MEDIA_VIDEO,
                        title = "Videos",
                        reason = "Measure shared video storage usage — typically the largest consumer of space — and detect duplicate recordings.",
                        minApi = 33,
                        maxApi = null,
                        isGranted = state.hasVideoAccess
                    )
                )
                add(
                    PermissionExplanation(
                        permissionName = PERM_READ_MEDIA_AUDIO,
                        title = "Music & Audio",
                        reason = "Analyze music tracks, voice recordings, and podcasts stored in shared audio collections.",
                        minApi = 33,
                        maxApi = null,
                        isGranted = state.hasAudioAccess
                    )
                )
                if (state.sdkInt >= 34) {
                    add(
                        PermissionExplanation(
                            permissionName = PERM_READ_MEDIA_VISUAL_USER_SELECTED,
                            title = "Selected Visual Media (Optional)",
                            reason = "Supports Android 14+ limited photo selection so you can share only chosen media items with DroidStorage.",
                            minApi = 34,
                            maxApi = null,
                            isGranted = state.hasPartialVisualAccess
                        )
                    )
                }
            }
        } else {
            listOf(
                PermissionExplanation(
                    permissionName = PERM_READ_EXTERNAL_STORAGE,
                    title = "Shared Media Storage",
                    reason = "Read shared images, videos, audio, and public media metadata on Android 10–12.",
                    minApi = 29,
                    maxApi = 32,
                    isGranted = state.hasLegacyReadStorage
                )
            )
        }
    }

    fun buildAppSettingsIntent(context: Context): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
