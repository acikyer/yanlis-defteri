package com.yanlisdefteri.app.e2e

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Açılıştan 3,5 sn sonra bir kez değişen ekran. */
@Composable
fun LateChange(working: Boolean = false) {
    var late by remember { mutableStateOf(false) }
    var pressed by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        delay(3_500)
        late = true
    }
    Column {
        Text(if (late) "Güncel" else "Eski")
        Text("Sayı $pressed")
        Button({ if (working) pressed++ }) { Text("1. satır") }
    }
}

/** Ölü kartın ortasında çalışan bir düğme: içinde ya da üstüne çizilmiş. */
@Composable
fun DeadCard(overlaid: Boolean) {
    var count by remember { mutableIntStateOf(0) }
    val say: @Composable () -> Unit = { Button({ count++ }) { Text("Say") } }
    Column {
        Text("Sayı $count")
        Box(contentAlignment = Alignment.Center) {
            Box(Modifier.size(240.dp).semantics { contentDescription = "Aç" }.clickable {}, Alignment.Center) {
                if (!overlaid) say()
            }
            if (overlaid) say()
        }
    }
}

@Composable
fun CoveredButton() {
    var count by remember { mutableIntStateOf(0) }
    Column {
        Text("Sayı $count")
        Box {
            Box(Modifier.size(64.dp).semantics { contentDescription = "Aç" }.clickable { count++ })
            Box(Modifier.size(64.dp).semantics { contentDescription = "Say" }.clickable { count++ })
        }
    }
}

@Composable
fun Sliders() {
    var level by remember { mutableFloatStateOf(1f) }
    Column {
        Slider(level, { level = it }, Modifier.semantics { contentDescription = "Gölge ayarı" })
        Slider(0f, {}, Modifier.semantics { contentDescription = "Ölü sürgü" })
    }
}

/** Kaydırılan sayfanın ekran altında kalan dikey listesi. */
@Composable
fun ListInScrollingPage() {
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Spacer(Modifier.height(300.dp))
        LazyColumn(Modifier.height(300.dp)) {
            items(30) { index -> Button({}) { Text("${index + 1}. satır") } }
        }
        Spacer(Modifier.height(900.dp))
    }
}
