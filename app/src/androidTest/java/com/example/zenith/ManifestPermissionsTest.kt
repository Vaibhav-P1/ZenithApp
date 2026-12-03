package com.example.zenith

import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Checks the merged manifest of the installed app, so a library cannot add a permission back. */
@RunWith(AndroidJUnit4::class)
class ManifestPermissionsTest {

    private fun requestedPermissions(): List<String> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val info = context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        return info.requestedPermissions?.toList().orEmpty()
    }

    @Test
    fun doesNotRequestDoNotDisturbAccess() {
        assertFalse(
            requestedPermissions().contains("android.permission.ACCESS_NOTIFICATION_POLICY")
        )
    }
}
