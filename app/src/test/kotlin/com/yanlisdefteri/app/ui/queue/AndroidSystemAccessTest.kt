package com.yanlisdefteri.app.ui.queue

import android.Manifest
import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowNetworkCapabilities

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(AndroidJUnit4::class)
class AndroidSystemAccessTest {
    private val application: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun connectivityFollowsValidatedCapabilityAndUnregisters() =
        runTest {
            val manager = application.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            shadowOf(manager).setNetworkCapabilities(manager.activeNetwork, ShadowNetworkCapabilities.newInstance())
            val seen = mutableListOf<Boolean>()
            val job = launch(UnconfinedTestDispatcher(testScheduler)) { AndroidConnectivity(application).online.toList(seen) }
            val callback = shadowOf(manager).networkCallbacks.single()
            val validated = ShadowNetworkCapabilities.newInstance()
            shadowOf(validated).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

            callback.onCapabilitiesChanged(ShadowNetwork.newInstance(1), validated)
            callback.onLost(ShadowNetwork.newInstance(1))
            job.cancel()
            testScheduler.advanceUntilIdle()

            assertEquals(listOf(false, true, false), seen)
            assertTrue(shadowOf(manager).networkCallbacks.isEmpty())
        }

    @Test
    fun permissionIsRequestedOnlyUntilMarked() {
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val permission = AndroidNotificationPermission(application)
        assertTrue(permission.shouldRequest())

        permission.markRequested()

        assertFalse(AndroidNotificationPermission(application).shouldRequest())
    }

    @Test
    fun grantedPermissionIsNotRequested() {
        shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        assertFalse(AndroidNotificationPermission(application).shouldRequest())
    }

    @Test
    @Config(sdk = [32])
    fun olderAndroidNeverRequests() {
        assertFalse(AndroidNotificationPermission(application).shouldRequest())
    }
}
