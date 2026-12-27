package com.yanlisdefteri.app.e2e

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp

/** Liste baştan her ayrılışta ve dönüşte bütün düğümlerini yeni kimlikle kurar. */
@Composable
fun RecreatedRows(rows: Int) {
    var pressed by remember { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    val away by remember { derivedStateOf { scroll.value > 0 } }
    Column {
        Text("Sayı $pressed")
        Column(Modifier.height(200.dp).verticalScroll(scroll)) {
            repeat(rows) { key(away, it) { Button({ pressed++ }) { Text("${it + 1}. satır") } } }
        }
    }
}

/** [hidden] doğruyken düğme yerinde durur ama kırpıldığı için görünmez. */
@Composable
fun BrieflyHiddenButton(hidden: () -> Boolean) {
    var pressed by remember { mutableIntStateOf(0) }
    val invisible = remember { hidden() }
    Column {
        Text("Sayı $pressed")
        Box(if (invisible) Modifier.size(0.dp).clipToBounds() else Modifier) {
            Button({ pressed++ }, Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)) { Text("Aç") }
        }
    }
}

/** Aynı adlı iki düğme birbirinden uzakta; yalnız alttaki ölüdür. */
@Composable
fun FarApartSameNames() {
    var pressed by remember { mutableIntStateOf(0) }
    Column {
        Text("Sayı $pressed")
        LazyColumn(Modifier.height(200.dp)) {
            items(12) { index ->
                when (index) {
                    0 -> Button({ pressed++ }) { Text("Sil") }
                    11 -> Button({}) { Text("Sil") }
                    else -> Text("$index. ara", Modifier.height(48.dp))
                }
            }
        }
    }
}
