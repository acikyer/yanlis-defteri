package com.yanlisdefteri.app.ui.scan

import androidx.camera.view.PreviewView
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private class RecordingTarget : PreviewTarget {
    val views = mutableListOf<PreviewView>()

    override fun attach(previewView: PreviewView) {
        views += previewView
    }
}

@RunWith(AndroidJUnit4::class)
class CameraPreviewTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aNewSessionIsAttachedToAFreshView() {
        val first = RecordingTarget()
        val second = RecordingTarget()
        var session by mutableStateOf(first)
        compose.setContent { CameraPreview(session) }
        compose.waitForIdle()
        assertEquals(1, first.views.size)

        session = second
        compose.waitForIdle()

        assertEquals(1, first.views.size)
        assertEquals(1, second.views.size)
        assertNotSame(first.views.single(), second.views.single())
    }
}
