package com.yanlisdefteri.app.e2e.paper

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraXConfig
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.scan.DetectedCode
import com.yanlisdefteri.app.scan.FramePoint
import com.yanlisdefteri.app.scan.ScanViewModel
import com.yanlisdefteri.app.testing.Covers
import com.yanlisdefteri.app.testing.samples.SampleEntry
import com.yanlisdefteri.app.testing.ui.ScreenAuditor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.lang.reflect.Modifier
import java.util.concurrent.Executor

/** Robolectric'te kamera yoktur; uygulamanın bastığı PDF'ten okunan karekod gerçek ekranın modeline verilir. */
@RunWith(AndroidJUnit4::class)
@Suppress("TooManyFunctions")
class ScanE2eTest : PaperE2eTest() {
    @Before
    fun phoneHasACamera() {
        shadowOf(context.packageManager).setSystemFeature(PackageManager.FEATURE_CAMERA_ANY, true)
    }

    // CameraX hazır olmazsa ekran "Kamera açılamadı" yazar; başlatma bekletilince okuma paneli açık kalır.
    private val held = mutableListOf<Runnable>()

    @Before
    fun cameraStaysStarting() {
        ProcessCameraProvider.shutdown()
        // Bekleyen iş tutulmazsa toplanır ve başlatma hataya döner.
        val never = Executor { held.add(it) }
        ProcessCameraProvider.configureInstance(
            CameraXConfig.Builder
                .fromConfig(Camera2Config.defaultConfig())
                .setCameraExecutor(never)
                .build(),
        )
    }

    @After
    fun releaseCamera() {
        ProcessCameraProvider.shutdown()
    }

    private fun entry() = app.entries.first()

    private fun printedCode(entry: SampleEntry): String {
        openPaper(listOf(entry))
        return printed()
            .pages
            .single()
            .codes
            .single()
    }

    private fun openScanner() {
        tab("Ana ekran")
        tap("Karekod oku")
        waitDescription("Kapat")
    }

    private fun allow() = shadowOf(context).grantPermissions(Manifest.permission.CAMERA)

    // Gezinme girdilerinin modelleri kitaplığın iç haritalarındadır; sınıf adına bağlanmadan aranır.
    private fun scanModel(): ScanViewModel {
        val queue = ArrayDeque<Any>(listOf(resumedActivity().viewModelStore))
        val seen = mutableSetOf<Int>()
        while (queue.isNotEmpty()) {
            val next = queue.removeFirst()
            if (next is ScanViewModel) return next
            if (seen.add(System.identityHashCode(next))) queue.addAll(children(next))
        }
        error("Karekod ekranının modeli yok")
    }

    private fun children(owner: Any): List<Any> =
        when {
            owner is Map<*, *> -> owner.values.filterNotNull()
            owner is Array<*> -> owner.filterNotNull()
            owner.javaClass.name.startsWith("androidx.") -> fields(owner)
            else -> emptyList()
        }

    private fun fields(owner: Any): List<Any> =
        generateSequence<Class<*>>(owner.javaClass) { it.superclass }
            .flatMap { it.declaredFields.asSequence() }
            .filterNot { Modifier.isStatic(it.modifiers) }
            .mapNotNull { field -> field.apply { isAccessible = true }.get(owner) }
            .toList()

    private fun show(code: String) {
        val corners = listOf(FramePoint(0.3f, 0.3f), FramePoint(0.7f, 0.3f), FramePoint(0.7f, 0.7f), FramePoint(0.3f, 0.7f))
        val model = scanModel()
        compose.runOnUiThread { model.onCodes(listOf(DetectedCode(code, corners))) }
        compose.waitForIdle()
    }

    private fun scanned(entry: SampleEntry) {
        val code = printedCode(entry)
        allow()
        openScanner()
        show(code)
        waitText("Çözüldü")
        shown(name(entry))
    }

    private fun events(entry: SampleEntry) =
        runBlocking {
            app.data.reviews
                .observeEvents()
                .first()
                .size
        } to stored(entry)

    private fun dueIds(daysLater: Long) =
        runBlocking {
            app.data.reviews
                .observeDue(app.today.plusDays(daysLater))
                .first()
                .map { it.id }
        }

    @Test
    @Covers("KRK-01")
    fun closeReturnsHome() {
        allow()
        launchHome()
        openScanner()

        tap("Kapat")

        shown("A4 hazırla")
        shown("Süreli deneme")
    }

    @Test
    @Covers("KRK-03")
    fun unsolvedMovesTheQuestionToTomorrowAndScanningResumes() {
        val entry = entry()
        scanned(entry)
        val count = events(entry).first

        click("Çözülemedi")

        waitText("Çözülemedi olarak kaydedildi")
        waitText("Karekodu kameraya gösterin")
        assertEquals(count + 1, events(entry).first)
        assertTrue(app.ids.getValue(entry.id) !in dueIds(0))
        assertTrue(app.ids.getValue(entry.id) in dueIds(1))
    }

    @Test
    @Covers("KRK-04")
    fun solvedMovesTheQuestionUpOneIntervalAndScanningResumes() {
        val entry = entry()
        // Yeni bir soru: ilk doğru cevap 1 günlük aralıktan 3 güne geçirir.
        runBlocking { app.reset(listOf(entry.copy(addedOn = app.today))) }
        val fresh = app.entries.single()
        scanned(fresh)
        val count = events(fresh).first

        click("Çözüldü")

        waitText("Çözüldü olarak kaydedildi")
        waitText("Karekodu kameraya gösterin")
        assertEquals(count + 1, events(fresh).first)
        assertTrue(app.ids.getValue(fresh.id) !in dueIds(2))
        assertTrue(app.ids.getValue(fresh.id) in dueIds(3))
    }

    @Test
    @Covers("KRK-05")
    fun foundQuestionOpensItsInformation() {
        val entry = entry()
        scanned(entry)

        click(name(entry))

        waitText("Soruyu sil")
        compose.onNodeWithText(name(entry)).assertExists()
    }

    @Test
    @Covers("KRK-06")
    fun dismissClosesTheQuestionWithoutMarkingIt() {
        val entry = entry()
        scanned(entry)
        val before = events(entry)

        tap("Vazgeç")

        waitText("Karekodu kameraya gösterin")
        absent("Çözüldü")
        assertEquals(before, events(entry))
    }

    @Test
    @Covers("KRK-07")
    fun allowButtonAsksForTheCameraPermissionAgain() {
        shadowOf(context.packageManager).setShouldShowRequestPermissionRationale(Manifest.permission.CAMERA, true)
        launchHome()
        openScanner()
        val first = shadowOf(resumedActivity()).lastRequestedPermission
        denyPending()
        waitText("İzin ver")

        click("İzin ver")

        val last = shadowOf(resumedActivity()).lastRequestedPermission
        assertNotSame(first, last)
        assertEquals(listOf(Manifest.permission.CAMERA), last.requestedPermissions.toList())
        allow()
        answerPending(PackageManager.PERMISSION_GRANTED)
        waitGone("İzin ver")
    }

    @Test
    @Covers("KRK-08")
    fun blockedPermissionOpensTheAppSettings() {
        launchHome()
        openScanner()
        denyPending()
        waitText("Ayarları aç")
        val activity = shadowOf(resumedActivity())

        click("Ayarları aç")

        val started = activity.nextStartedActivity
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started.action)
        assertEquals("package:${context.packageName}", started.dataString)
    }

    private fun denyPending() = answerPending(PackageManager.PERMISSION_DENIED)

    private fun answerPending(result: Int) {
        val activity = resumedActivity()
        compose.runOnUiThread {
            val request = shadowOf(activity).lastRequestedPermission
            // Çerçeve yanıtı iletirken bu bayrağı indirir; indirilmezse ikinci istek hiç sorulmaz.
            val pending = Activity::class.java.getDeclaredField("mHasCurrentPermissionsRequest")
            pending.isAccessible = true
            pending.setBoolean(activity, false)
            activity.onRequestPermissionsResult(
                request.requestCode,
                request.requestedPermissions,
                IntArray(request.requestedPermissions.size) { result },
            )
        }
        compose.waitForIdle()
    }

    @Test
    fun noButtonIsDead() {
        allow()
        val code = printedCode(entry())

        val open = {
            launchHome()
            openScanner()
            show(code)
            waitText("Çözüldü")
        }
        open()
        probe(emptyMap(), open)
    }

    // Yatay hal ScanLandscapeTest içindedir.
    @Test
    @Config(qualifiers = "w360dp-h640dp-xhdpi", fontScale = 2.0f)
    fun auditWithLargeText() = audit()

    @Test
    @Config(qualifiers = "w360dp-h640dp-night-xhdpi")
    fun auditInDarkTheme() = audit()

    @Test
    fun audit() {
        val entry = entry()
        scanned(entry)

        val expected = listOf("KRK-01", "KRK-03", "KRK-04", "KRK-05", "KRK-06")
        val matched =
            ScreenAuditor(compose, listOf("Karekod okuma"), expected, mapOf("soru" to setOf(name(entry))), setOf("KRK-05"))
                .audit()
                .matched
                .map { it.code }

        assertEquals(emptyList<String>(), expected - matched.toSet())
    }
}
