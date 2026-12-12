package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
internal fun StarMemory(solve: () -> Unit) {
    var stars by rememberSaveable { mutableStateOf((0..8).shuffled().take(3).toIntArray()) }
    var showing by rememberSaveable { mutableStateOf(true) }
    var found by rememberSaveable { mutableIntStateOf(0) }
    var retry by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(stars, showing) {
        if (showing) {
            delay(2700)
            showing = false
        }
    }
    Text(when {
        showing && retry -> "حاول ثانيةً، احفظ مواقع النجوم الجديدة"
        showing -> "احفظ مواقع النجوم الثلاث"
        else -> "أين اختبأت النجوم؟  ${found.countOneBits()} / 3"
    })
    Tiles(3, { index ->
        if ((showing && index in stars) || found and (1 shl index) != 0) "★" else ""
    }) { index ->
        if (!showing && found.countOneBits() < 3) {
            if (index in stars) {
                found = found or (1 shl index)
                if (found.countOneBits() == 3) solve()
            } else {
                found = 0
                retry = true
                stars = (0..8).shuffled().take(3).toIntArray()
                showing = true
            }
        }
    }
    TextButton(onClick = { showing = true; retry = false; found = 0 }) { Text("عرض النجوم مجددًا") }
}

@Composable
internal fun HiddenPairs(solve: () -> Unit) {
    val deck = rememberSaveable { "◆★●◆★●".toList().shuffled().joinToString("") }
    var first by rememberSaveable { mutableIntStateOf(-1) }
    var second by rememberSaveable { mutableIntStateOf(-1) }
    var matched by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(second) {
        if (second >= 0) {
            delay(850)
            first = -1
            second = -1
        }
    }
    Text("طابق الأزواج المخفية  ${matched.countOneBits() / 2} / 3")
    Tiles(2, { i ->
        if (i == first || i == second || matched and (1 shl i) != 0) deck[i].toString() else ""
    }) { i ->
        if (second < 0 && i != first && matched and (1 shl i) == 0) {
            when {
                first < 0 -> first = i
                deck[first] != deck[i] -> second = i
                else -> {
                    matched = matched or (1 shl first) or (1 shl i)
                    first = -1
                    if (matched.countOneBits() == 6) solve()
                }
            }
        }
    }
}

@Composable
private fun Tiles(rows: Int, face: (Int) -> String, select: (Int) -> Unit) {
    repeat(rows) { row ->
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(3) { col ->
                val i = row * 3 + col
                val mark = face(i)
                Button(
                    onClick = { select(i) },
                    modifier = Modifier.weight(1f).height(68.dp),
                    shape = RoundedCornerShape(19.dp),
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        if (mark.isEmpty()) Color(0xFF523572) else Color(0xFFF8DBAA),
                        if (mark.isEmpty()) Color.White else Color(0xFF3E175F)
                    )
                ) {
                    AnimatedContent(mark, label = "reveal") {
                        Text(it.ifEmpty { (i + 1).toString() }, fontSize = if (it.isEmpty()) 18.sp else 30.sp)
                    }
                }
            }
        }
    }
}
