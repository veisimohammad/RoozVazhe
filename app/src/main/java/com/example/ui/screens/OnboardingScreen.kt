package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.CefrLevel
import com.example.data.model.TtsAccent
import com.example.domain.TehranJalaliCalendar
import com.example.domain.toFa
import com.example.ui.PlacementTestUiState
import com.example.ui.components.LtrTextBlock
import com.example.ui.theme.LocalExtendedTypography
import com.example.ui.theme.RoozDimens
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    placementState: PlacementTestUiState,
    onStartPlacementTest: () -> Unit,
    onAnswerPlacement: (String, Boolean) -> Unit,
    onDismissPlacement: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onComplete: (CefrLevel, Int, Int, Int, TtsAccent) -> Unit
) {
    val ext = LocalExtendedTypography.current
    var selectedLevel by remember { mutableStateOf(CefrLevel.A1) }
    var dailyTarget by remember { mutableIntStateOf(5) }
    var startHour by remember { mutableIntStateOf(9) }
    var endHour by remember { mutableIntStateOf(21) }
    var selectedAccent by remember { mutableStateOf(TtsAccent.US) }

    if (placementState.active) {
        PlacementTestContent(
            state = placementState,
            onAnswer = onAnswerPlacement,
            onAcceptLevel = { level ->
                selectedLevel = level
                onDismissPlacement()
            },
            onCancel = onDismissPlacement
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(RoozDimens.screenMargin),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(RoozDimens.cardGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "خوش آمدید به روزواژه",
                    style = ext.headlineEmphasized,
                    color = MaterialTheme.colorScheme.primary
                )
                TextButton(
                    onClick = { onComplete(selectedLevel, dailyTarget, startHour * 60, endHour * 60, selectedAccent) },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("رد شدن")
                }
            }

            Text(
                text = "برنامه کاملاً آفلاین یادگیری واژگان انگلیسی ویژه فارسی‌زبانان. تنظیمات زیر را می‌توانید هر زمان تغییر دهید.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Placement test CTA card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Icon(
                            Icons.Rounded.Quiz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "آزمون تعیین سطح اختیاری (۲۰ سؤال)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        text = "اگر از سطح خود مطمئن نیستید، این آزمون کوتاه سطح پیشنهادی را مشخص می‌کند.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Button(
                        onClick = onStartPlacementTest,
                        modifier = Modifier.testTag("start_placement_test_button")
                    ) {
                        Text("شروع آزمون تعیین سطح")
                    }
                }
            }

            // Starting level
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Text("سطح شروع یادگیری", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                    ) {
                        CefrLevel.entries.forEach { level ->
                            FilterChip(
                                selected = selectedLevel == level,
                                onClick = { selectedLevel = level },
                                label = { Text(level.labelFa) }
                            )
                        }
                    }
                }
            }

            // Daily target
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                ) {
                    Text(
                        "تعداد واژه جدید در روز: ${dailyTarget.toFa()}",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Slider(
                        value = dailyTarget.toFloat(),
                        onValueChange = { dailyTarget = it.roundToInt().coerceIn(1, 20) },
                        valueRange = 1f..20f,
                        steps = 18
                    )
                }
            }

            // Active hours (Tehran time)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                ) {
                    Text(
                        "ساعات فعال یادآوری (به وقت تهران)",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "شروع: ${TehranJalaliCalendar.formatMinutesFa(startHour * 60)} — پایان: ${TehranJalaliCalendar.formatMinutesFa(endHour * 60)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Slider(
                        value = startHour.toFloat(),
                        onValueChange = {
                            val h = it.roundToInt().coerceIn(5, 20)
                            startHour = h
                            if (endHour <= startHour) endHour = (startHour + 2).coerceAtMost(23)
                        },
                        valueRange = 5f..20f,
                        steps = 14
                    )
                    Slider(
                        value = endHour.toFloat(),
                        onValueChange = { endHour = it.roundToInt().coerceIn((startHour + 1).coerceAtMost(23), 23) },
                        valueRange = 6f..23f,
                        steps = 16
                    )
                }
            }

            // Accent
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Text("لهجه تلفظ انگلیسی", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)) {
                        TtsAccent.entries.forEach { accent ->
                            FilterChip(
                                selected = selectedAccent == accent,
                                onClick = { selectedAccent = accent },
                                label = { Text(accent.labelFa) }
                            )
                        }
                    }
                }
            }

            // Notifications permission explanation
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                        Text("مجوز اعلان‌ها", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        "برای ارسال یادآوری واژگان در طول روز و دکمه‌های سریع «یاد گرفتم»، «بعداً» و «تلفظ»، به مجوز اعلان نیاز داریم.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)) {
                        OutlinedButton(onClick = onRequestNotificationPermission) {
                            Text("فعال‌سازی اعلان")
                        }
                        OutlinedButton(onClick = onSendTestNotification) {
                            Text("اعلان آزمایشی")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(RoozDimens.sm))

            Button(
                onClick = { onComplete(selectedLevel, dailyTarget, startHour * 60, endHour * 60, selectedAccent) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("onboarding_finish_button")
            ) {
                Text("شروع یادگیری")
            }

            Spacer(modifier = Modifier.height(RoozDimens.md))
        }
    }
}

@Composable
private fun PlacementTestContent(
    state: PlacementTestUiState,
    onAnswer: (String, Boolean) -> Unit,
    onAcceptLevel: (CefrLevel) -> Unit,
    onCancel: () -> Unit
) {
    val ext = LocalExtendedTypography.current
    val result = state.result
    var manualOverride by remember(result?.recommendedLevel) {
        mutableStateOf(result?.recommendedLevel?.let(CefrLevel::fromCode) ?: CefrLevel.A1)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(RoozDimens.screenMargin),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(RoozDimens.cardGap)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("آزمون تعیین سطح", style = ext.titleEmphasized)
                TextButton(onClick = onCancel) { Text("انصراف") }
            }

            if (result != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Text(
                            "نتیجه: ${result.totalCorrect.toFa()} از ${result.totalQuestions.toFa()} پاسخ صحیح",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "سطح پیشنهادی: ${CefrLevel.fromCode(result.recommendedLevel).labelFa}",
                            style = ext.labelEmphasized,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            result.explanationFa,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Text("امتیاز به تفکیک سطح", style = MaterialTheme.typography.titleSmall)
                        result.levelScores.forEach { score ->
                            Column(verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(CefrLevel.fromCode(score.level).labelFa, style = MaterialTheme.typography.bodyMedium)
                                    Text("${score.correct.toFa()}/${score.total.toFa()}", style = MaterialTheme.typography.labelLarge)
                                }
                                LinearProgressIndicator(
                                    progress = { score.ratio },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Text("تأیید یا تغییر دستی سطح شروع", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                            CefrLevel.entries.forEach { lvl ->
                                FilterChip(
                                    selected = manualOverride == lvl,
                                    onClick = { manualOverride = lvl },
                                    label = { Text(lvl.code) }
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = { onAcceptLevel(manualOverride) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text("انتخاب سطح ${manualOverride.code}")
                }
            } else {
                val question = state.questions.getOrNull(state.currentIndex)
                if (question == null) {
                    Text("سؤال‌ها در حال آماده‌سازی هستند...")
                    return@Column
                }
                val progress = (state.currentIndex + 1).toFloat() / state.questions.size.coerceAtLeast(1)
                Text(
                    "سؤال ${(state.currentIndex + 1).toFa()} از ${state.questions.size.toFa()} • سطح ${question.target.level}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(RoozDimens.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Text(
                            if (question.enToFa) "معنی فارسی این واژه چیست؟" else "معادل انگلیسی این معنی چیست؟",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (question.enToFa) {
                            LtrTextBlock {
                                Text(
                                    question.target.word,
                                    style = ext.vocabWordDisplay,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Text(
                                question.target.meaningFa,
                                style = ext.headlineEmphasized,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                question.options.forEach { option ->
                    OutlinedButton(
                        onClick = { onAnswer(question.target.id, option.id == question.target.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        if (question.enToFa) {
                            Text(option.meaningFa, style = MaterialTheme.typography.bodyLarge)
                        } else {
                            LtrTextBlock {
                                Text(option.word, style = ext.vocabWordCompact)
                            }
                        }
                    }
                }
            }
        }
    }
}
