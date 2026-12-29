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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import com.example.data.model.ReviewMode
import com.example.domain.LearningState
import com.example.domain.PersianSearchNormalizer
import com.example.domain.toFa
import com.example.ui.ReviewQuestionItem
import com.example.ui.components.CefrBadge
import com.example.ui.components.LtrTextBlock
import com.example.ui.components.PronunciationIconButton
import com.example.ui.theme.LocalExtendedTypography
import com.example.ui.theme.RoozDimens

/**
 * Supports all 6 review modes:
 * FLASHCARD, MULTIPLE_CHOICE, EN_TO_FA, FA_TO_EN, LISTENING, SPELLING.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewScreen(
    dueCount: Int,
    enabledModes: Set<ReviewMode>,
    onToggleMode: (ReviewMode) -> Unit,
    onBuildSession: (String?) -> List<ReviewQuestionItem>,
    onRecordAnswer: (String, Boolean, ReviewMode, (LearningState) -> Unit) -> Unit,
    onPronounce: (String) -> Unit
) {
    val ext = LocalExtendedTypography.current
    var session by remember { mutableStateOf<List<ReviewQuestionItem>>(emptyList()) }
    var currentIndex by remember { mutableIntStateOf(0) }
    var lastWordId by remember { mutableStateOf<String?>(null) }
    var correctCount by remember { mutableIntStateOf(0) }
    var wrongCount by remember { mutableIntStateOf(0) }
    var sessionFinished by remember { mutableStateOf(false) }

    var flashcardRevealed by remember(currentIndex, session) { mutableStateOf(false) }
    var answeredCorrect by remember(currentIndex, session) { mutableStateOf<Boolean?>(null) }
    var spellingInput by remember(currentIndex, session) { mutableStateOf("") }

    fun advance() {
        val current = session.getOrNull(currentIndex)
        lastWordId = current?.target?.id
        if (currentIndex + 1 >= session.size) {
            sessionFinished = true
        } else {
            currentIndex++
        }
    }

    fun submitAnswer(isCorrect: Boolean, item: ReviewQuestionItem) {
        if (answeredCorrect != null) return
        answeredCorrect = isCorrect
        if (isCorrect) correctCount++ else wrongCount++
        onRecordAnswer(item.target.id, isCorrect, item.mode) {}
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
            Text("مرور و آزمون", style = ext.headlineEmphasized)

            if (session.isEmpty() || sessionFinished) {
                if (sessionFinished) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(RoozDimens.md),
                            verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                        ) {
                            Text(
                                "پایان جلسه مرور!",
                                style = ext.titleEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "پاسخ صحیح: ${correctCount.toFa()} • پاسخ نادرست: ${wrongCount.toFa()}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            if (wrongCount > 0) {
                                Text(
                                    "واژه‌های نادرست به صف یادگیری و یادآوری بازگردانده شدند.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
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
                        Text(
                            if (dueCount > 0) "${dueCount.toFa()} واژه برای مرور سررسید دارید."
                            else "همه مرورهای امروز انجام شده، اما می‌توانید تمرین آزاد داشته باشید.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text("روش‌های فعال مرور:", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs),
                            verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                        ) {
                            ReviewMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = mode in enabledModes,
                                    onClick = { onToggleMode(mode) },
                                    label = { Text(mode.labelFa) }
                                )
                            }
                        }
                    }
                }

                Button(
                    onClick = {
                        session = onBuildSession(lastWordId)
                        currentIndex = 0
                        correctCount = 0
                        wrongCount = 0
                        sessionFinished = false
                        flashcardRevealed = false
                        answeredCorrect = null
                        spellingInput = ""
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("start_review_session_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.size(RoozDimens.xs))
                    Text(if (sessionFinished) "شروع جلسه جدید" else "شروع مرور")
                }
                return@Column
            }

            // Active review question
            val item = session[currentIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "سؤال ${(currentIndex + 1).toFa()} از ${session.size.toFa()} • ${item.mode.labelFa}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CefrBadge(level = item.target.level)
            }
            LinearProgressIndicator(
                progress = { (currentIndex + 1).toFloat() / session.size.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth()
            )

            // Prompt Card
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(RoozDimens.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    when (item.mode) {
                        ReviewMode.FLASHCARD -> {
                            LtrTextBlock {
                                Text(item.target.word, style = ext.vocabWordDisplay, color = MaterialTheme.colorScheme.primary)
                            }
                            PronunciationIconButton(onClick = { onPronounce(item.target.word) })
                            if (flashcardRevealed) {
                                Text(item.target.meaningFa, style = ext.headlineEmphasized, textAlign = TextAlign.Center)
                            }
                        }
                        ReviewMode.MULTIPLE_CHOICE, ReviewMode.EN_TO_FA -> {
                            Text("معنی فارسی این واژه چیست؟", style = MaterialTheme.typography.bodyMedium)
                            LtrTextBlock {
                                Text(item.target.word, style = ext.vocabWordDisplay, color = MaterialTheme.colorScheme.primary)
                            }
                            PronunciationIconButton(onClick = { onPronounce(item.target.word) })
                        }
                        ReviewMode.FA_TO_EN -> {
                            Text("معادل انگلیسی این معنی چیست؟", style = MaterialTheme.typography.bodyMedium)
                            Text(item.target.meaningFa, style = ext.headlineEmphasized, textAlign = TextAlign.Center)
                        }
                        ReviewMode.LISTENING -> {
                            Text("به تلفظ گوش دهید و معنی درست را انتخاب کنید:", style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = { onPronounce(item.target.word) }) {
                                Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null)
                                Spacer(modifier = Modifier.size(RoozDimens.xs))
                                Text("پخش تلفظ واژه")
                            }
                        }
                        ReviewMode.SPELLING -> {
                            Text("املای انگلیسی این معنی را بنویسید:", style = MaterialTheme.typography.bodyMedium)
                            Text(item.target.meaningFa, style = ext.headlineEmphasized, textAlign = TextAlign.Center)
                            PronunciationIconButton(onClick = { onPronounce(item.target.word) })
                        }
                    }
                }
            }

            // Interaction area
            when (item.mode) {
                ReviewMode.FLASHCARD -> {
                    if (!flashcardRevealed) {
                        Button(
                            onClick = { flashcardRevealed = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null)
                            Spacer(modifier = Modifier.size(RoozDimens.xs))
                            Text("نمایش پاسخ")
                        }
                    } else if (answeredCorrect == null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                        ) {
                            Button(
                                onClick = { submitAnswer(true, item) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Text("بلد بودم")
                            }
                            OutlinedButton(
                                onClick = { submitAnswer(false, item) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(52.dp)
                            ) {
                                Text("فراموش کردم")
                            }
                        }
                    }
                }
                ReviewMode.MULTIPLE_CHOICE, ReviewMode.EN_TO_FA, ReviewMode.FA_TO_EN, ReviewMode.LISTENING -> {
                    item.options.forEach { opt ->
                        val isTarget = opt.id == item.target.id
                        OutlinedButton(
                            onClick = { submitAnswer(isTarget, item) },
                            enabled = answeredCorrect == null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            if (item.mode == ReviewMode.FA_TO_EN) {
                                LtrTextBlock { Text(opt.word, style = ext.vocabWordCompact) }
                            } else {
                                Text(opt.meaningFa, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
                ReviewMode.SPELLING -> {
                    LtrTextBlock {
                        OutlinedTextField(
                            value = spellingInput,
                            onValueChange = { spellingInput = it },
                            label = { Text("English spelling") },
                            singleLine = true,
                            enabled = answeredCorrect == null,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (answeredCorrect == null) {
                        Button(
                            onClick = {
                                val normalizedUser = PersianSearchNormalizer.normalizeEnglishSpelling(spellingInput)
                                val normalizedTarget = PersianSearchNormalizer.normalizeEnglishSpelling(item.target.word)
                                submitAnswer(normalizedUser == normalizedTarget, item)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                        ) {
                            Text("بررسی املا")
                        }
                    }
                }
            }

            // Immediate feedback
            answeredCorrect?.let { correct ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (correct) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.errorContainer
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                        ) {
                            Icon(
                                imageVector = if (correct) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                                contentDescription = null,
                                tint = if (correct) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = if (correct) "آفرین! پاسخ صحیح است." else "نادرست — به صف یادآوری بازگردانده شد.",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (correct) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        if (!correct) {
                            LtrTextBlock {
                                Text(
                                    text = "${item.target.word} = ${item.target.meaningFa}",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
                Button(
                    onClick = { advance() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Text(if (currentIndex + 1 >= session.size) "مشاهده نتیجه" else "سؤال بعدی")
                }
            }
        }
    }
}
