package com.yanlisdefteri.app.review

import android.Manifest
import android.app.Activity
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.theme.YanlisDefteriTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class NotificationPermissionTest {
    @get:Rule
    val compose = createComposeRule()

    private val application = ApplicationProvider.getApplicationContext<Application>()
    private val notifications = application.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val asked = mutableListOf<Any?>()
    private var grant = true

    private val registry =
        object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(
                requestCode: Int,
                contract: ActivityResultContract<I, O>,
                input: I,
                options: ActivityOptionsCompat?,
            ) {
                asked += input
                if (grant) {
                    shadowOf(application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
                    shadowOf(notifications).setNotificationsEnabled(true)
                }
                dispatchResult(requestCode, if (grant) Activity.RESULT_OK else Activity.RESULT_CANCELED, null)
            }
        }

    @Before
    fun setUp() {
        shadowOf(application).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        shadowOf(notifications).setNotificationsEnabled(false)
    }

    private fun show() {
        val gateway = FakeSettingsGateway().apply { settings.value = settings.value.copy(reminderEnabled = false) }
        val viewModel = ReviewSettingsViewModel(SavedStateHandle(), gateway) {}
        val owner =
            object : ActivityResultRegistryOwner {
                override val activityResultRegistry = registry
            }
        compose.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                YanlisDefteriTheme { ReviewSettingsDestination(viewModel, listOf(1, 3), {}) }
            }
        }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Günde")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Günlük bildirim").performClick()
    }

    @Test
    fun grantedPermissionTurnsReminderOn() {
        show()

        compose.onNodeWithText("Günlük bildirim").assertIsOn()
        compose.onNodeWithText("Ayarları aç").assertDoesNotExist()
        assertEquals(listOf<Any?>(Manifest.permission.POST_NOTIFICATIONS), asked)
    }

    @Test
    fun deniedPermissionLeavesReminderOffWithWarning() {
        grant = false

        show()

        compose.onNodeWithText("Günlük bildirim").assertIsOff()
        compose.onNodeWithText("Ayarları aç").assertIsDisplayed()
        assertEquals(listOf<Any?>(Manifest.permission.POST_NOTIFICATIONS), asked)
    }
}
