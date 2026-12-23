package com.shiftsync.app.security

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.security.NetworkSecurityPolicy
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import com.shiftsync.app.MainActivity
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Verify the installed target APK and the real MainActivity bootstrap. */
class DemoBoundaryDeviceTest {
    @get:Rule
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun installedDemoHasNoNetworkPermissionOrBackupAndShowsBoundary() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertTrue(Manifest.permission.INTERNET !in (info.requestedPermissions ?: emptyArray()))
        assertFalse(context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
        assertFalse(NetworkSecurityPolicy.getInstance().isCleartextTrafficPermitted)
        val banner = "Demo only — use sample data, not real employee information."
        ui.waitUntil(timeoutMillis = 30_000) {
            ui.onAllNodesWithText(banner).fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText(banner).assertIsDisplayed()
    }
}
