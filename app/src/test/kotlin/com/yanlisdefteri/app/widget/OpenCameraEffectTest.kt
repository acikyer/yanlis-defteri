package com.yanlisdefteri.app.widget

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.ui.navigation.CameraRoute
import com.yanlisdefteri.app.ui.navigation.GalleryRoute
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.navigation.PdfPagesRoute
import com.yanlisdefteri.app.ui.navigation.SettingsRoute
import com.yanlisdefteri.app.ui.navigation.SharedPhotosRoute
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Kamera grafiği eklendiğinde aynı dokunuş kod değişmeden kamerayı açar. */
@RunWith(AndroidJUnit4::class)
class OpenCameraEffectTest {
    @get:Rule
    val compose = createComposeRule()

    private lateinit var navController: NavHostController
    private var requested by mutableStateOf(false)

    private fun open(coldTap: Boolean) {
        requested = coldTap
        compose.setContent {
            navController = rememberNavController()
            NavHost(navController, startDestination = HomeRoute) {
                composable<HomeRoute> { Text("ana") }
                composable<SettingsRoute> { Text("ayar") }
                composable<CameraRoute> { Text("kamera") }
                composable<SharedPhotosRoute> { Text("paylaşılan") }
                composable<GalleryRoute> { Text("galeri") }
                composable<PdfPagesRoute> { Text("pdf") }
            }
            OpenCameraEffect(navController, requested) { requested = false }
        }
        compose.waitForIdle()
    }

    private fun tap() {
        compose.runOnIdle { requested = true }
        compose.waitForIdle()
    }

    private fun cameras() =
        compose.runOnIdle { navController.currentBackStack.value.count { it.destination.hasRoute<CameraRoute>() } }

    private fun go(route: Any) {
        compose.runOnIdle { navController.navigate(route) }
        compose.waitForIdle()
    }

    private fun topCamera() = compose.runOnIdle { navController.currentBackStackEntry?.toRoute<CameraRoute>() }

    private fun assertPlainCameraOpensOver(special: CameraRoute) {
        open(coldTap = false)
        go(special)

        tap()
        tap()

        assertEquals(CameraRoute(), topCamera())
        assertEquals(2, cameras())
        compose.runOnIdle { navController.popBackStack() }
        assertEquals(special, topCamera())
    }

    private fun topEntryId() = compose.runOnIdle { navController.currentBackStackEntry?.id }

    private fun assertPlainCameraOpensOverSelection(selection: Any) {
        open(coldTap = false)
        tap()
        go(selection)
        val selectionId = topEntryId()

        tap()
        val cameraId = topEntryId()
        tap()

        assertEquals(cameraId, topEntryId())
        assertEquals(CameraRoute(), topCamera())
        assertEquals(2, cameras())
        compose.runOnIdle { navController.popBackStack() }
        assertEquals(selectionId, topEntryId())
    }

    @Test
    fun tapKeepsTheSharedPhotoSelectionAboveTheCamera() = assertPlainCameraOpensOverSelection(SharedPhotosRoute)

    @Test
    fun tapKeepsTheGallerySelectionAboveTheCamera() = assertPlainCameraOpensOverSelection(GalleryRoute)

    @Test
    fun tapKeepsThePdfPageSelectionAboveTheCamera() = assertPlainCameraOpensOverSelection(PdfPagesRoute(uri = "content://pdf/1"))

    @Test
    fun tapKeepsTheSolutionPhotoCameraUnderThePlainOne() = assertPlainCameraOpensOver(CameraRoute(singleShot = true))

    @Test
    fun tapKeepsTheRetakeCameraUnderThePlainOne() = assertPlainCameraOpensOver(CameraRoute(retakePhotoId = "7"))

    @Test
    fun tapOverASpecialCameraNeverPopsItForAnOlderPlainSession() {
        open(coldTap = false)
        tap()
        go(SettingsRoute)
        go(CameraRoute(singleShot = true))

        tap()

        assertEquals(CameraRoute(), topCamera())
        compose.runOnIdle { navController.popBackStack() }
        assertEquals(CameraRoute(singleShot = true), topCamera())
    }

    @Test
    fun tapReturnsToThePlainSessionBelowTheCurrentScreen() {
        open(coldTap = false)
        tap()
        val session = compose.runOnIdle { navController.currentBackStackEntry?.id }
        go(SettingsRoute)

        tap()

        assertEquals(session, compose.runOnIdle { navController.currentBackStackEntry?.id })
        assertEquals(1, cameras())
    }

    @Test
    fun coldTapOpensTheCameraOnceAndBackReturnsHome() {
        open(coldTap = true)

        assertEquals(1, cameras())
        compose.runOnIdle { navController.popBackStack() }
        assertEquals(0, cameras())
    }

    @Test
    fun warmTapsNeverStackASecondCamera() {
        open(coldTap = false)
        tap()
        compose.runOnIdle { navController.navigate(SettingsRoute) }

        tap()
        tap()

        assertEquals(1, cameras())
    }
}
