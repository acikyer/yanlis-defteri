package com.yanlisdefteri.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yanlisdefteri.app.testing.captureScreen
import com.yanlisdefteri.app.ui.icons.AppIcons
import com.yanlisdefteri.app.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Tasarım çizimleriyle gözle karşılaştırılacak görüntüleri üretir. */
@RunWith(AndroidJUnit4::class)
class ComponentGalleryTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun controls() {
        val files = compose.captureScreen("gallery-controls") { Controls() }

        assertEquals(listOf("gallery-controls-light.png", "gallery-controls-dark.png"), files.map { it.name })
        assertThemesRendered(files)
        listOf("Süz", "PRIMARY", "Çözdüm", "Matematik", "Konular", "Model").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
        compose.onNodeWithContentDescription("Ara").assertIsDisplayed()
    }

    @Test
    fun lists() {
        val files = compose.captureScreen("gallery-lists") { Lists() }

        assertThemesRendered(files)
        listOf("Fotoğraf çek", "A4 düzeni", "Karekod ekle", "10 soru", "5 soruyu göster", "Ana ekran").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
    }

    @Test
    fun dialog() {
        val files =
            compose.captureScreen("gallery-dialog") {
                ConfirmDialog("Soru silinsin mi?", "Silinen soru geri gelmez.", "Sil", "Vazgeç", {}, {}, true)
            }

        assertThemesRendered(files)
        listOf("Soru silinsin mi?", "Silinen soru geri gelmez.", "Sil", "Vazgeç").forEach {
            compose.onNodeWithText(it).assertIsDisplayed()
        }
    }

    private fun assertThemesRendered(files: List<File>) {
        val (light, dark) = files.map { checkNotNull(BitmapFactory.decodeFile(it.path)) { "Görüntü okunamadı: $it" } }
        listOf(light, dark).forEach { bitmap ->
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            assertTrue("Görüntü tek renk", pixels.any { it != pixels.first() })
        }
        assertFalse("Açık ve koyu görüntü aynı", light.sameAs(dark))
    }
}

@Composable
private fun Controls() {
    Column {
        TopHeader("Süz", subtitle = "Dokunmadığın alan değişmez", onBack = {}) {
            AppIconButton(AppIcons.Search, "Ara", {})
        }
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(ButtonKind.PRIMARY, ButtonKind.SECONDARY, ButtonKind.TONAL, ButtonKind.OUTLINED).forEach {
                AppButton(it.name, {}, Modifier.fillMaxWidth(), it, AppIcons.Camera)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton("Sil", {}, Modifier.weight(1f), ButtonKind.DANGER)
                AppButton("Çözdüm", {}, Modifier.weight(1f), ButtonKind.SUCCESS)
            }
            ChipGrid(listOf("Matematik", "Fen Bilimleri", "Türkçe"), { it }, { it == "Matematik" }, {})
            SegmentedControl(listOf("Konular", "Kitaplar"), 0, {})
            AppTextField("gorsel-okuyan-model", {}, "Model")
        }
    }
}

@Composable
private fun Lists() {
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().gridBackground(AppTheme.colors.hero).padding(20.dp)) {
            AppButton("Fotoğraf çek", {}, kind = ButtonKind.LIGHT, icon = AppIcons.Camera)
        }
        Column(Modifier.weight(1f).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ProgressBar(0.6f, Modifier.padding(top = 16.dp))
            ValueRow("Konu", "Olasılık, Üçgenler", {})
            SettingRow(AppIcons.Page, "A4 düzeni", {}, subtitle = "İki sütun, karekod açık")
            CheckboxRow("Günlük bildirim", true, {}, subtitle = "Tekrar bekleyen soru varsa gelir")
            CheckboxRow("Karekod ekle", false, {})
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp, 48.dp).handRing(), contentAlignment = Alignment.Center) {
                    Text("6", style = AppTheme.typography.displaySmall, color = AppTheme.colors.ink)
                }
                Stepper(10, {}, 1..20, Modifier.padding(start = 40.dp), valueText = "10 soru")
            }
        }
        BottomActionBar { AppButton("5 soruyu göster", {}, Modifier.fillMaxWidth()) }
        BottomNavBar(
            items =
                listOf(
                    BottomNavItem(0, "Ana ekran", AppIcons.Home),
                    BottomNavItem(1, "Defter", AppIcons.Book),
                    BottomNavItem(2, "Konular", AppIcons.Topics),
                    BottomNavItem(3, "A4", AppIcons.Page),
                ),
            selected = 0,
            onSelect = {},
            onAdd = {},
        )
    }
}
