package com.example.ui.challenges

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmChallengeGenerator
import com.example.data.local.WordDifficulty
import com.example.ui.components.IconAction
import com.example.ui.components.PatternGrid
import com.example.ui.components.QuietButton
import com.example.ui.icons.Icons
import com.example.ui.theme.clockStyle
import kotlinx.coroutines.delay

@Composable
internal fun WordChallenge(difficulty: WordDifficulty, language: String, onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var word by rememberSaveable { mutableStateOf(AlarmChallengeGenerator.generateRandomWord(difficulty, language)) }
    var typed by rememberSaveable { mutableStateOf("") }
    val matched = AlarmChallengeGenerator.matchedPrefix(word, typed)
    val focus = remember { FocusRequester() }
    LaunchedEffect(word) { focus.requestFocus() }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Instruction("اكتب الكلمة")
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(48.dp))
            // Letters light up as they are typed. Colour alone never breaks the joins of Arabic letters.
            Text(
                buildAnnotatedString {
                    withStyle(SpanStyle(color = colors.onSurface)) { append(word.take(matched)) }
                    append(word.drop(matched))
                },
                Modifier.weight(1f, fill = false).semantics { contentDescription = word },
                style = MaterialTheme.typography.displayLarge, color = colors.outline, textAlign = TextAlign.Center
            )
            IconAction(Icons.Refresh, "كلمة أخرى", {
                word = AlarmChallengeGenerator.generateRandomWord(difficulty, language)
                typed = ""
                onProgress(0f)
            })
        }
        Spacer(Modifier.height(12.dp))
        val wrong = typed.isNotBlank() && matched < AlarmChallengeGenerator.simplify(typed).length
        BasicTextField(
            typed,
            {
                typed = it
                val now = AlarmChallengeGenerator.matchedPrefix(word, it)
                onProgress(now.toFloat() / word.length)
                if (AlarmChallengeGenerator.isSameWord(word, it)) onSolved()
            },
            Modifier.widthIn(max = 420.dp).fillMaxWidth().focusRequester(focus).semantics { contentDescription = "اكتب الكلمة" },
            textStyle = MaterialTheme.typography.titleLarge.copy(
                color = if (wrong) colors.error else colors.onSurface, textAlign = TextAlign.Center
            ),
            singleLine = true,
            cursorBrush = SolidColor(colors.onSurface),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                // Suggestions would give the word away.
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Done,
                hintLocales = LocaleList(Locale(if (language == "EN") "en" else "ar"))
            ),
            decorationBox = { field ->
                Box(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(colors.surfaceContainerHigh).padding(16.dp),
                    contentAlignment = Alignment.Center
                ) { field() }
            }
        )
    }
}

@Composable
internal fun MathChallenge(onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    var problem by remember { mutableStateOf(AlarmChallengeGenerator.generateMathChallenge()) }
    var answer by remember { mutableStateOf("") }
    var mistakes by remember { mutableIntStateOf(0) }
    val expected = problem.expectedAnswer.toString()

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Instruction(if (mistakes > 0 && answer.isEmpty()) "ليست الإجابة، حاول مجدداً" else "ما الناتج؟", mistakes > 0 && answer.isEmpty())
        Spacer(Modifier.height(8.dp))
        val tight = LocalTight.current
        val slots = @Composable {
            Slots(expected.length, answer.length) {
                Text(answer.getOrNull(it)?.toString().orEmpty(), style = clockStyle(30.sp), color = colors.onSurface)
            }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            // On a narrow phone the answer moves to a line of its own.
            FlowRow(Modifier.nudge(mistakes), Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally), itemVerticalAlignment = Alignment.CenterVertically) {
                Text(
                    problem.expression.substringBefore(if (tight) " ?" else " ="),
                    style = clockStyle(if (tight) 34.sp else 52.sp), color = colors.onSurface
                )
                if (tight) slots()
            }
        }
        if (!tight) {
            Spacer(Modifier.height(12.dp))
            slots()
        }
        Spacer(Modifier.height(16.dp))
        Keypad(
            onDigit = {
                if (answer.length < expected.length) answer += it
                when {
                    answer == expected -> onSolved()
                    answer.length == expected.length -> {
                        answer = ""
                        mistakes++
                        // A sum nobody can crack at 5 am is swapped for another after a few tries.
                        if (mistakes % 3 == 0) problem = AlarmChallengeGenerator.generateMathChallenge()
                    }
                }
                onProgress(answer.length.toFloat() / expected.length)
            },
            onErase = { answer = answer.dropLast(1); onProgress(answer.length.toFloat() / expected.length) }
        )
    }
}

/** [own] is the user's saved pattern, drawn from memory; without it a new one is shown to trace. */
@Composable
internal fun PatternChallenge(own: List<Int>?, onProgress: (Float) -> Unit, onSolved: () -> Unit) {
    val target = remember(own) { own ?: AlarmChallengeGenerator.generateRandomPattern() }
    var hint by rememberSaveable { mutableStateOf(own == null) }
    var verdict by remember { mutableStateOf<Boolean?>(null) }
    var mistakes by rememberSaveable { mutableIntStateOf(0) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Instruction(
            when {
                verdict == false -> "ليس هذا المسار، حاول مجدداً"
                own != null -> "ارسم نمطك المحفوظ"
                else -> "ارسم المسار بإصبعك دون أن ترفعه"
            },
            wrong = verdict == false
        )
        PatternGrid(
            if (hint) target else emptyList(),
            {
                verdict = it == target
                if (it == target) {
                    onProgress(1f)
                    onSolved()
                } else {
                    mistakes++
                }
            },
            Modifier.nudge(mistakes).widthIn(max = 300.dp).fillMaxWidth(),
            verdict
        )
        LaunchedEffect(mistakes) {
            delay(1_600)
            if (verdict == false) verdict = null
        }
        if (own != null) {
            QuietButton(if (hint) "إخفاء النمط" else "نسيت النمط", { hint = !hint }, icon = if (hint) null else Icons.Eye)
        }
    }
}
