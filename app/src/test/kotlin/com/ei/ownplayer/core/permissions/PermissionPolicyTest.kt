package com.ei.ownplayer.core.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionPolicyTest {
    @Test fun `Android 12 and 12L read videos through the storage permission`() {
        assertEquals(MediaPermissionPolicy.LEGACY_STORAGE, MediaPermissionPolicy.permissionFor(31))
        assertEquals(MediaPermissionPolicy.LEGACY_STORAGE, MediaPermissionPolicy.permissionFor(32))
    }

    @Test fun `Android 13 and later read videos through the video permission`() {
        assertEquals(MediaPermissionPolicy.VIDEO, MediaPermissionPolicy.permissionFor(33))
        assertEquals(MediaPermissionPolicy.VIDEO, MediaPermissionPolicy.permissionFor(36))
        assertEquals(MediaPermissionPolicy.VIDEO, MediaPermissionPolicy.permissionFor(37))
    }

    @Test fun `the permission names are the platform ones`() {
        assertEquals("android.permission.READ_MEDIA_VIDEO", MediaPermissionPolicy.VIDEO)
        assertEquals("android.permission.READ_EXTERNAL_STORAGE", MediaPermissionPolicy.LEGACY_STORAGE)
    }

    @Test fun `a runtime notification request exists from Android 13 only`() {
        assertFalse(NotificationPolicy.needsRuntimeRequest(31))
        assertFalse(NotificationPolicy.needsRuntimeRequest(32))
        assertTrue(NotificationPolicy.needsRuntimeRequest(33))
        assertTrue(NotificationPolicy.needsRuntimeRequest(36))
    }
}
