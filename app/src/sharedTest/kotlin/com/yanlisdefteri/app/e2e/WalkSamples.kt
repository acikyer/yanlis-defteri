package com.yanlisdefteri.app.e2e

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
private fun FirstRow(onClick: () -> Unit = {}) {
    Button(onClick) { Text("1. satır") }
}

/** Ekranın altında kalan yatay liste; son öğesi [lastLabel]. */
@Composable
fun NestedRowBelowFold(lastLabel: String) {
    var pressed by remember { mutableStateOf("") }
    Column {
        Text("Seçilen $pressed")
        LazyColumn {
            items(24) { index -> Button({ pressed = "d$index" }) { Text("${index + 1}. satır") } }
            item {
                LazyRow {
                    items(12) { index -> Button({ pressed = "y$index" }) { Text("${index + 1}. satır") } }
                    item { Button({}) { Text(lastLabel) } }
                }
            }
        }
    }
}

/** Üçüncü sayfadaki liste. */
@Composable
fun ListOnLaterPage(lastLabel: String) {
    HorizontalPager(rememberPagerState { 3 }, Modifier.fillMaxSize()) { page ->
        if (page < 2) {
            Text("Sayfa $page", Modifier.fillMaxSize())
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(20) { index -> Button({}) { Text("${index + 1}. satır") } }
                item { Button({}) { Text(lastLabel) } }
            }
        }
    }
}

/** Her biri görünümün yarısından uzun kartlar. */
@Composable
fun TallCards() {
    LazyColumn {
        items(6) { index -> Button({}, Modifier.fillMaxWidth().height(470.dp)) { Text("${index + 1}. satır") } }
    }
}

@Composable
fun TwoLineRow() {
    Column(Modifier.clickable {}.size(200.dp)) {
        Text("Say")
        Text("alt yazı")
    }
}

@Composable
fun Countdown(working: Boolean = false) {
    var left by remember { mutableIntStateOf(60) }
    var pressed by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1_000)
            left--
        }
    }
    Column {
        Text("Kalan $left")
        Text("Sayı $pressed")
        FirstRow { if (working) pressed++ }
    }
}

@Composable
fun LateData() {
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1_000)
        loaded = true
    }
    Column {
        FirstRow()
        if (loaded) Text("Veri geldi")
    }
}

@Composable
fun LoadingScreen() {
    CircularProgressIndicator()
}
