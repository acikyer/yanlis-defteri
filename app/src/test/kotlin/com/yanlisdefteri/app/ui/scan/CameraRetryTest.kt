package com.yanlisdefteri.app.ui.scan

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CameraRetryTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var camera: CameraRetry

    @Test
    fun retryStartsANewAttemptOnlyAfterAFailure() {
        compose.setContent { camera = rememberCameraRetry() }
        compose.runOnIdle {
            camera.retry()
            assertEquals(0, camera.attempt)
            camera.fail()
            assertTrue(camera.failed)
            camera.retry()

            assertFalse(camera.failed)
            assertEquals(1, camera.attempt)
        }
    }

    @Test
    fun comingBackToTheFrontClearsTheFailure() {
        compose.setContent { camera = rememberCameraRetry() }
        compose.runOnIdle { camera.fail() }

        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        compose.runOnIdle {
            assertFalse(camera.failed)
            assertEquals(1, camera.attempt)
        }
    }
}
