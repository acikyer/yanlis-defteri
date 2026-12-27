package com.yanlisdefteri.app.e2e

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
<<<<<<< HEAD
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
=======
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
>>>>>>> origin/main
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.ScrollAxisRange
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.scrollBy
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.verticalScrollAxisRange
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp

/** Yarım görünen 5. satır, liste ilk kaydığı anda yeni kimlikle kurulur. */
@Composable
fun RowRebuiltWhileWalking() {
    val list = rememberLazyListState()
    val latch = remember { booleanArrayOf(false) }
    val rebuilt by remember {
        derivedStateOf {
            if (list.firstVisibleItemScrollOffset > 0) latch[0] = true
            latch[0]
        }
    }
    LazyColumn(Modifier.height(200.dp), list) {
        items(12) { index -> key(index == 4 && rebuilt) { Button({}) { Text("${index + 1}. satır") } } }
    }
}

/** Görünen "Aç" düğmesinin adaşı kırpıldığı için hiçbir konumda görünmez. */
@Composable
fun HiddenNamesake() {
    Column {
        Button({}) { Text("Aç") }
        Box(Modifier.size(0.dp).clipToBounds()) { Button({}) { Text("Aç") } }
    }
}

/** Aralığı hep sıfır bildiren listede üstteki "Aç" kırpık, alttaki görünürdür. */
@Composable
fun HiddenNamesakeInSilentList() {
    val silent = Modifier.semantics { verticalScrollAxisRange = ScrollAxisRange({ 0f }, { 0f }) }
    LazyColumn(silent.height(200.dp)) {
        items(20) { index ->
            when (index) {
                0 ->
                    Box(Modifier.size(1.dp).clipToBounds()) {
                        Button({}, Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)) { Text("Aç") }
                    }
                19 -> Button({}) { Text("Aç") }
                else -> Text("$index. ara", Modifier.height(48.dp))
            }
        }
    }
}

/** Listenin altındaki kayabilen metin alanının sonundaki düğme ölüdür. */
@Composable
fun DeadTrailingIcon() {
    val text = rememberTextFieldState()
    LazyColumn(Modifier.size(320.dp, 200.dp)) {
        items(8) { Text("$it. ara", Modifier.height(48.dp)) }
        item {
            TextField(text, label = { Text("Model") }, lineLimits = TextFieldLineLimits.SingleLine, trailingIcon = {
                IconButton({}, Modifier.semantics { contentDescription = "Sil" }) { Text("x") }
            })
        }
    }
}

/** Kaydırılabildiğini söyleyip konum bildirmeyen kabın içindeki düğmenin yeri bulunamaz. */
@Composable
fun ButtonInUnwalkableContainer() {
    Box(Modifier.semantics { scrollBy { _, _ -> true } }) { Button({}) { Text("Aç") } }
}

<<<<<<< HEAD
/** Ortasından açılan tembel sıra; başa sarılınca ilk görünen düğmeler yeni kimlikle kurulur. */
@Composable
fun RowStartingInTheMiddle() {
    var pressed by remember { mutableIntStateOf(0) }
    Column {
        Text("Sayı $pressed")
        LazyRow(Modifier.width(240.dp), rememberLazyListState(initialFirstVisibleItemIndex = 10)) {
            items(20) { index -> Button({ pressed++ }) { Text("${index + 1}. satır") } }
        }
    }
}

=======
>>>>>>> origin/main
/** Tıklanan, sırada ilk gelen sabit başlığın altında aynı adlı satırlar; yalnız 12. satır ölüdür. */
@Composable
fun PinnedHeaderRows() {
    var pressed by remember { mutableIntStateOf(0) }
    val scroll = rememberScrollState()
    Column {
        Text("Sayı $pressed")
        Column(Modifier.height(240.dp).verticalScroll(scroll)) {
            val pinned = Modifier.offset { IntOffset(0, scroll.value) }
            Text("Aç", pinned.height(48.dp).clickable { pressed++ })
            repeat(16) { index -> Button({ if (index != 11) pressed++ }) { Text("Say") } }
        }
    }
}
