package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Pattern
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Snooze
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.alarm.AlarmChallengeGenerator
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.data.local.DismissMethod
import com.example.data.local.PatternMode
import com.example.ui.components.PatternLockCanvas
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SuccessMint
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.roundToInt

@Composable
fun AlarmRingingScreen(
    alarm: AlarmEntity,
    wordLanguage: String,
    cachedTempC: Double?,
    cachedCondition: String?,
    cityName: String,
    isTestMode: Boolean,
    snoozeCount: Int = 0,
    onDismissCompleted: () -> Unit,
    onSnooze: () -> Unit
) {
    var currentTimeMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val cal = remember(currentTimeMillis) {
        Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
    }
    val (timeStr, periodStr) = AlarmScheduler.formatTime12Hour(
        cal.get(Calendar.HOUR_OF_DAY),
        cal.get(Calendar.MINUTE)
    )

    val pulseTransition = rememberInfiniteTransition(label = "ring_pulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.18f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sunrise_glow"
    )
    val glowColor = MaterialTheme.colorScheme.primary

    val bgGradient = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.22f),
            MaterialTheme.colorScheme.background
        )
    )

    val remainingSnoozes = if (alarm.maxSnoozes == 0) {
        Int.MAX_VALUE
    } else {
        (alarm.maxSnoozes - snoozeCount).coerceAtLeast(0)
    }
    val canSnooze = isTestMode || alarm.maxSnoozes == 0 || remainingSnoozes > 0

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgGradient)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(glowColor.copy(alpha = glowAlpha), Color.Transparent),
                            center = Offset(size.width / 2f, size.height),
                            radius = size.height * 0.75f
                        )
                    )
                }
        )
        Column(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isTestMode) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = "وضع تجربة المنبه",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Pulsing Aurora Halo + Alarm Icon
            Box(
                modifier = Modifier.size(88.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(86.dp)
                        .scale(pulseScale)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.3f), CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                        .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Alarm,
                        contentDescription = "المنبه يرن",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = timeStr,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 62.sp),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = periodStr,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }

            Text(
                text = alarm.label.ifBlank { "وقت الاستيقاظ!" },
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            if (cachedTempC != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(50.dp),
                    modifier = Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                        RoundedCornerShape(50.dp)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WbSunny,
                            contentDescription = "الطقس",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$cityName • ${cachedTempC.roundToInt()}°C ${cachedCondition.orEmpty()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Active Challenge Glass Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                            )
                        ),
                        MaterialTheme.shapes.large
                    ),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (alarm.getDismissMethodEnum()) {
                        DismissMethod.WORD -> {
                            RandomWordChallengeSection(
                                difficulty = alarm.getWordDifficultyEnum(),
                                language = wordLanguage,
                                onSolved = onDismissCompleted
                            )
                        }
                        DismissMethod.PATTERN -> {
                            PatternChallengeSection(
                                patternMode = alarm.getPatternModeEnum(),
                                customPattern = alarm.getCustomPatternList(),
                                onSolved = onDismissCompleted
                            )
                        }
                        DismissMethod.MATH -> {
                            MathChallengeSection(onSolved = onDismissCompleted)
                        }
                        DismissMethod.TAP -> {
                            TapChallengeSection(onSolved = onDismissCompleted)
                        }
                        DismissMethod.SLIDE -> {
                            SlideToDismissSection(onSolved = onDismissCompleted)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            OutlinedButton(
                onClick = onSnooze,
                enabled = canSnooze,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("snooze_button"),
                shape = RoundedCornerShape(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Snooze,
                    contentDescription = "غفوة",
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        isTestMode -> "إغلاق التجربة"
                        !canSnooze -> "انتهت مرات الغفوة (${alarm.maxSnoozes}) — أكمِل التحدي"
                        alarm.maxSnoozes == 0 -> "غفوة (${alarm.snoozeMinutes} دقائق)"
                        else -> "غفوة (${alarm.snoozeMinutes} د • متبقي $remainingSnoozes)"
                    },
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
private fun RandomWordChallengeSection(
    difficulty: com.example.data.local.WordDifficulty,
    language: String,
    onSolved: () -> Unit
) {
    var targetWord by remember {
        mutableStateOf(AlarmChallengeGenerator.generateRandomWord(difficulty, language))
    }
    var userInput by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    val normalizedTarget = targetWord.trim()
    val normalizedInput = userInput.trim()

    LaunchedEffect(normalizedInput) {
        if (normalizedInput.equals(normalizedTarget, ignoreCase = true) && normalizedTarget.isNotEmpty()) {
            delay(180L)
            onSolved()
        }
    }

    Text(
        text = "اكتب الكلمة العشوائية لإغلاق المنبه",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = "أدخل الأحرف مطابقةً تماماً كما تظهر أدناه",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(16.dp))

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val annotated = buildAnnotatedString {
                normalizedTarget.forEachIndexed { idx, ch ->
                    val typedChar = normalizedInput.getOrNull(idx)
                    val color = when {
                        typedChar == null -> MaterialTheme.colorScheme.onPrimaryContainer
                        typedChar.equals(ch, ignoreCase = true) -> SuccessMint
                        else -> DangerRed
                    }
                    withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) {
                        append(ch)
                    }
                }
            }
            Text(
                text = annotated,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 28.sp,
                    letterSpacing = 1.sp
                ),
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center
            )
            IconButton(
                onClick = {
                    targetWord = AlarmChallengeGenerator.generateRandomWord(difficulty, language)
                    userInput = ""
                    isError = false
                },
                modifier = Modifier.testTag("refresh_word_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "تبديل الكلمة",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    val progress = if (normalizedTarget.isEmpty()) 0f else {
        val matching = normalizedTarget.indices.count { i ->
            normalizedInput.getOrNull(i)?.equals(normalizedTarget[i], ignoreCase = true) == true
        }
        matching.toFloat() / normalizedTarget.length.toFloat()
    }
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(50.dp)),
        color = SuccessMint,
        trackColor = MaterialTheme.colorScheme.surfaceVariant
    )

    Spacer(modifier = Modifier.height(14.dp))

    OutlinedTextField(
        value = userInput,
        onValueChange = {
            userInput = it
            isError = false
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("random_word_input"),
        label = { Text("اكتب الكلمة هنا") },
        singleLine = true,
        isError = isError,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = {
            if (userInput.trim().equals(normalizedTarget, ignoreCase = true)) {
                onSolved()
            } else {
                isError = true
            }
        }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
        )
    )

    if (isError) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "الكلمة غير مطابقة، حاول مرة أخرى",
            style = MaterialTheme.typography.bodySmall,
            color = DangerRed
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    Button(
        onClick = {
            if (userInput.trim().equals(normalizedTarget, ignoreCase = true)) {
                onSolved()
            } else {
                isError = true
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("verify_word_button"),
        shape = RoundedCornerShape(14.dp)
    ) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text("تأكيد وإيقاف المنبه", style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
private fun PatternChallengeSection(
    patternMode: PatternMode,
    customPattern: List<Int>,
    onSolved: () -> Unit
) {
    val targetPattern = remember(patternMode, customPattern) {
        if (patternMode == PatternMode.CUSTOM_PATTERN && customPattern.size >= 4) {
            customPattern
        } else {
            AlarmChallengeGenerator.generateRandomPattern(length = 5)
        }
    }

    var showHint by remember(patternMode) {
        mutableStateOf(patternMode == PatternMode.RANDOM_TRACE)
    }
    var isError by remember { mutableStateOf(false) }
    var isSuccess by remember { mutableStateOf(false) }

    LaunchedEffect(isError) {
        if (isError) {
            delay(900L)
            isError = false
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (patternMode == PatternMode.CUSTOM_PATTERN) {
                    "ارسم نمطك المحفوظ لإغلاق المنبه"
                } else {
                    "تتبّع النمط الظاهر على الشبكة"
                },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "اسحب بإصبعك بدءاً من النقطة المضيئة (${targetPattern.size} نقاط)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (patternMode == PatternMode.CUSTOM_PATTERN) {
            TextButton(onClick = { showHint = !showHint }) {
                Icon(
                    imageVector = Icons.Filled.Visibility,
                    contentDescription = "إظهار النمط",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (showHint) "إخفاء" else "تلميح")
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    Box(
        modifier = Modifier
            .widthIn(max = 270.dp)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(8.dp)
            .testTag("alarm_pattern_grid")
    ) {
        PatternLockCanvas(
            targetPattern = targetPattern,
            showTargetHint = showHint,
            interactive = !isSuccess,
            isErrorState = isError,
            isSuccessState = isSuccess,
            onPatternCompleted = { drawn ->
                if (drawn == targetPattern) {
                    isSuccess = true
                    onSolved()
                } else {
                    isError = true
                }
            }
        )
    }

    Spacer(modifier = Modifier.height(8.dp))

    AnimatedContent(targetState = Triple(isSuccess, isError, targetPattern.size), label = "pattern_status") { (ok, err, size) ->
        Text(
            text = when {
                ok -> "أحسنت! تم التحقق من النمط بنجاح"
                err -> "النمط غير متطابق، اسحب من النقطة الأولى وحاول مجدداً"
                else -> "وصّل $size نقاط بالترتيب الصحيح"
            },
            style = MaterialTheme.typography.labelLarge,
            color = when {
                ok -> SuccessMint
                err -> DangerRed
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            },
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun MathChallengeSection(onSolved: () -> Unit) {
    var problem by remember { mutableStateOf(AlarmChallengeGenerator.generateMathChallenge()) }
    var input by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    Text(
        text = "حل المسألة الحسابية",
        style = MaterialTheme.typography.titleMedium
    )
    Spacer(modifier = Modifier.height(12.dp))

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = problem.expression,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = input.ifEmpty { "؟" },
                style = MaterialTheme.typography.headlineLarge,
                color = if (isError) DangerRed else MaterialTheme.colorScheme.primary
            )
        }
    }

    Spacer(modifier = Modifier.height(14.dp))

    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf("DEL", "0", "OK")
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    val isOk = key == "OK"
                    val isDel = key == "DEL"
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                when {
                                    isDel -> {
                                        if (input.isNotEmpty()) input = input.dropLast(1)
                                        isError = false
                                    }
                                    isOk -> {
                                        if (input.toIntOrNull() == problem.expectedAnswer) {
                                            onSolved()
                                        } else {
                                            isError = true
                                            input = ""
                                        }
                                    }
                                    else -> {
                                        if (input.length < 5) {
                                            input += key
                                            isError = false
                                            if (input.toIntOrNull() == problem.expectedAnswer) {
                                                onSolved()
                                            }
                                        }
                                    }
                                }
                            },
                        color = when {
                            isOk -> MaterialTheme.colorScheme.primary
                            isDel -> MaterialTheme.colorScheme.errorContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            when {
                                isDel -> Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                    contentDescription = "مسح",
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                isOk -> Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "تأكيد",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                                else -> Text(
                                    text = key,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TapChallengeSection(onSolved: () -> Unit) {
    val totalTaps = 10
    var taps by remember { mutableIntStateOf(0) }

    Text(
        text = "تحدي النقر المتتابع",
        style = MaterialTheme.typography.titleMedium
    )
    Text(
        text = "اضغط $totalTaps مرات متتالية لتنشيط استيقاظك",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(16.dp))

    Text(
        text = "$taps / $totalTaps",
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(modifier = Modifier.height(10.dp))
    LinearProgressIndicator(
        progress = { taps / totalTaps.toFloat() },
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50.dp))
    )
    Spacer(modifier = Modifier.height(18.dp))

    Button(
        onClick = {
            taps += 1
            if (taps >= totalTaps) {
                onSolved()
            }
        },
        modifier = Modifier
            .size(120.dp)
            .testTag("tap_challenge_button"),
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary
        )
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.TouchApp,
                contentDescription = "اضغط هنا",
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text("اضغط", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun SlideToDismissSection(onSolved: () -> Unit) {
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    val thumbSizeDp = 56.dp

    Text(
        text = "اسحب للإيقاف",
        style = MaterialTheme.typography.titleMedium
    )
    Spacer(modifier = Modifier.height(16.dp))

    androidx.compose.runtime.CompositionLocalProvider(
        androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(RoundedCornerShape(50.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .onSizeChanged { size -> trackWidthPx = size.width.toFloat() }
                .padding(4.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = "اسحب لإغلاق المنبه",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.Center)
            )

            val maxDrag = (trackWidthPx - 160f).coerceAtLeast(100f)

            Box(
                modifier = Modifier
                    .offset { IntOffset(dragOffsetPx.roundToInt(), 0) }
                    .size(thumbSizeDp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .pointerInput(maxDrag) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragOffsetPx >= maxDrag * 0.78f) {
                                    onSolved()
                                } else {
                                    dragOffsetPx = 0f
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                change.consume()
                                dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(0f, maxDrag)
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = "اسحب للإيقاف",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}
