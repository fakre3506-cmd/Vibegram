package com.example

import android.Manifest
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppPackagingRobolectricTest {

    @Test
    fun vibeGramPackagingBrandingPermissionsAndRoutesAreValid() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val pm = context.packageManager

        // App name is VibeGram
        assertEquals("VibeGram", context.getString(R.string.app_name))

        // Launcher icon & round icon resources resolve
        val appInfo = pm.getApplicationInfo(context.packageName, 0)
        assertTrue(appInfo.icon != 0)
        assertNotNull(context.getDrawable(R.mipmap.ic_launcher))
        assertNotNull(context.getDrawable(R.mipmap.ic_launcher_round))
        assertNotNull(context.getDrawable(R.drawable.vibegram_launcher_fg))
        assertNotNull(context.getDrawable(R.drawable.ic_notification_vibegram))

        // Required permissions declared, no prohibited broad storage permissions
        val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val permissions = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(Manifest.permission.INTERNET in permissions)
        assertTrue(Manifest.permission.ACCESS_NETWORK_STATE in permissions)
        assertTrue(Manifest.permission.CAMERA in permissions)
        assertTrue(Manifest.permission.RECORD_AUDIO in permissions)
        assertTrue(Manifest.permission.POST_NOTIFICATIONS in permissions)
        assertFalse("android.permission.READ_EXTERNAL_STORAGE" in permissions)
        assertFalse("android.permission.READ_MEDIA_IMAGES" in permissions)
        assertFalse("android.permission.READ_MEDIA_VIDEO" in permissions)

        // All main navigation tabs have unique non-blank routes
        val routes = MainTab.entries.map { it.route }
        assertEquals(routes.size, routes.distinct().size)
        assertTrue(routes.all { it.isNotBlank() })
    }
}
