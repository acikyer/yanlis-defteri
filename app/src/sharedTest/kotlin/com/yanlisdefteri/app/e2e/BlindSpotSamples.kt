package com.yanlisdefteri.app.e2e

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

/** Açılıştan 2,5 sn sonra kendiliğinden değişen ekranda basıştan 1 sn sonra tepki veren düğme. */
@Composable
fun DelayedReaction() {
    var late by remember { mutableStateOf(false) }
    var pressed by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        delay(2_500)
        late = true
    }
    Column {
        Text(if (late) "Güncel" else "Eski")
        Text("Sayı $pressed")
        Button({
            scope.launch {
                delay(1_000)
                pressed++
            }
        }) { Text("1. satır") }
    }
}

/** Veri ilk açılışta geç gelir, sonraki açılışlarda [cache] içinden hazırdır; düğme ölüdür. */
@Composable
fun CachedData(cache: MutableState<Boolean>) {
    LaunchedEffect(Unit) {
        if (!cache.value) {
            delay(3_500)
            cache.value = true
        }
    }
    Column {
        Text(if (cache.value) "Güncel" else "Eski")
        Button({}) { Text("1. satır") }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BottomSheet(height: Dp) {
    var open by remember { mutableStateOf(true) }
    var count by remember { mutableIntStateOf(0) }
    Text(if (open) "Açık" else "Kapalı")
    if (open) {
        ModalBottomSheet(onDismissRequest = { open = false }) {
            Column(Modifier.fillMaxWidth().height(height)) {
                Text("Sayı $count")
                Button({ count++ }) { Text("Say") }
            }
        }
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

/** Yalnız ekran okuyucu eylemi çalışan, dokunuşa bağlı olmayan düğme. */
@Composable
fun SemanticsOnlyButton() {
    var count by remember { mutableIntStateOf(0) }
    Column {
        Text("Sayı $count")
        Box(
            Modifier.size(64.dp).semantics {
                contentDescription = "Aç"
                onClick {
                    count++
                    true
                }
            },
        )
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
