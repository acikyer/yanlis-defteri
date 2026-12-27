package com.yanlisdefteri.app.e2e

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.yanlisdefteri.app.testing.catalog.CatalogRow

/** Araçların kendi testleri için uydurma liste. */
val sampleCatalog =
    listOf("Say", "Aç", "Gönder", "Bildirim", "Gölge ayarı", "Pasif", "{n}. satır", "{ders}")
        .mapIndexed { index, label -> CatalogRow("Örnek", "ORN-$index", label, "x") }

val sampleValues = mapOf("ders" to setOf("Matematik", "Fen"))

@Composable
fun GoodScreen() {
    var count by remember { mutableStateOf(0) }
    var checked by remember { mutableStateOf(false) }
    var level by remember { mutableStateOf(0f) }
    var open by remember { mutableStateOf(false) }
    val context = LocalContext.current
    Column {
        Text("Sayı $count")
        Button(onClick = { count++ }) { Text("Say") }
        Button(onClick = { open = true }) { Text("Aç") }
        Button(onClick = { context.startActivity(Intent(Intent.ACTION_SEND).setType("text/plain")) }) { Text("Gönder") }
        Switch(checked, { checked = it }, Modifier.semantics { contentDescription = "Bildirim" })
        Slider(level, { level = it }, Modifier.semantics { contentDescription = "Gölge ayarı" })
        Button(onClick = {}, enabled = false) { Text("Pasif") }
        if (open) Text("Açıldı")
    }
}

@Composable
fun DeadScreen() {
    Column {
        Button(onClick = {}) { Text("Say") }
        Button(onClick = {}) { Text("Aç") }
    }
}

@Composable
fun FaultyScreen() {
    Column {
        Button(onClick = {}) { Text("Sil") }
        Box(Modifier.size(48.dp).clickable {})
        Box(Modifier.size(48.dp).clickable {})
        Box(Modifier.size(20.dp).semantics { contentDescription = "Say" }.clickable {})
        Box(Modifier.size(0.dp).semantics { contentDescription = "Aç" }.clickable {})
        Button(onClick = {}, modifier = Modifier.offset(x = 2000.dp)) { Text("Gönder") }
    }
}

@Composable
fun LongList(lastLabel: String) {
    var pressed by remember { mutableStateOf("") }
    Column {
        Text("Seçilen $pressed")
        LazyColumn {
            items(28) { index ->
                Button(onClick = { pressed = "$index" }) { Text("${index + 1}. satır") }
            }
            item { Button(onClick = {}) { Text(lastLabel) } }
        }
    }
}
