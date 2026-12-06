package com.droidstorage.app

import com.droidstorage.app.permissions.StoragePermissionHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoragePermissionHelperTest {

    @Test
    fun `requests READ_EXTERNAL_STORAGE on Android 10 through 12`() {
        for (api in 29..32) {
            val perms = StoragePermissionHelper.requiredMediaPermissionsForApi(api)
            assertEquals(listOf(StoragePermissionHelper.PERM_READ_EXTERNAL_STORAGE), perms)
        }
    }

    @Test
    fun `requests granular media permissions on Android 13`() {
        val perms = StoragePermissionHelper.requiredMediaPermissionsForApi(33)
        assertEquals(
            listOf(
                StoragePermissionHelper.PERM_READ_MEDIA_IMAGES,
                StoragePermissionHelper.PERM_READ_MEDIA_VIDEO,
                StoragePermissionHelper.PERM_READ_MEDIA_AUDIO
            ),
            perms
        )
    }

    @Test
    fun `includes READ_MEDIA_VISUAL_USER_SELECTED on Android 14 through 16`() {
        for (api in 34..36) {
            val perms = StoragePermissionHelper.requiredMediaPermissionsForApi(api)
            assertEquals(4, perms.size)
            assertTrue(StoragePermissionHelper.PERM_READ_MEDIA_VISUAL_USER_SELECTED in perms)
        }
    }

    @Test
    fun `evaluates partial selected-photos access on Android 14+`() {
        val state = StoragePermissionHelper.evaluateState(sdkInt = 35) { perm ->
            perm == StoragePermissionHelper.PERM_READ_MEDIA_VISUAL_USER_SELECTED
        }
        assertFalse(state.isFullMediaGranted)
        assertTrue(state.hasAnyMediaAccess)
        assertTrue(state.isSelectedPhotosOnly)
        assertEquals("Selected Visuals Only", state.statusLabel)
    }

    @Test
    fun `evaluates full media access and denied states accurately`() {
        val fullApi36 = StoragePermissionHelper.evaluateState(sdkInt = 36) { perm ->
            perm in setOf(
                StoragePermissionHelper.PERM_READ_MEDIA_IMAGES,
                StoragePermissionHelper.PERM_READ_MEDIA_VIDEO,
                StoragePermissionHelper.PERM_READ_MEDIA_AUDIO
            )
        }
        assertTrue(fullApi36.isFullMediaGranted)
        assertFalse(fullApi36.isSelectedPhotosOnly)

        val deniedApi30 = StoragePermissionHelper.evaluateState(sdkInt = 30, userDeniedPreviously = true) { false }
        assertFalse(deniedApi30.isFullMediaGranted)
        assertFalse(deniedApi30.hasAnyMediaAccess)
        assertTrue(deniedApi30.userDeniedPreviously)
        assertEquals(1, StoragePermissionHelper.buildExplanations(deniedApi30).size)
    }
}
