package com.yanlisdefteri.app.ui.gallery

import androidx.compose.ui.test.junit4.ComposeContentTestRule
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.testing.drawPaper
import com.yanlisdefteri.app.testing.fakeUri

internal fun galleryState(
    count: Int = 12,
    selection: List<Long> = emptyList(),
    measured: Map<Long, Boolean> = selection.associateWith { false },
) = GalleryUiState(
    access = GalleryAccess.FULL,
    photos = (1L..count).map { GalleryPhoto(it, fakeUri(it)) },
    selection = selection,
    measured = measured,
)

internal class GalleryHarness(
    private val compose: ComposeContentTestRule,
) {
    val events = mutableListOf<String>()
    val actions =
        GalleryActions(
            onBack = { events += "back" },
            onOpenCamera = { events += "camera" },
            onPickPdf = { events += "pdf" },
            onToggle = { events += "toggle $it" },
            onRequestPermission = { events += "request" },
            onOpenSettings = { events += "settings" },
            onPickFromSystem = { events += "system" },
            onRetry = { events += "retry" },
            onSubmit = { events += "submit" },
        )

    fun show(
        state: GalleryUiState,
        permanentlyDenied: Boolean = false,
        name: String = "gallery",
        readable: Boolean = true,
    ) {
        compose.captureScreen(name) {
            GalleryContent(
                state = state,
                permanentlyDenied = permanentlyDenied,
                loadThumbnail = { uri, _ -> if (readable) drawPaper(170, 218, uri.lastPathSegment?.toInt() ?: 0) else null },
                actions = actions,
            )
        }
    }
}
