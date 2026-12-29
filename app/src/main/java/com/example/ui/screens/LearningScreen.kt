package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.VocabItem
import com.example.domain.toFa
import com.example.ui.components.CategoryBadge
import com.example.ui.components.CefrBadge
import com.example.ui.components.LtrTextBlock
import com.example.ui.components.PronunciationIconButton
import com.example.ui.theme.LocalExtendedTypography
import com.example.ui.theme.RoozDimens

/**
 * Dedicated focused Learning Screen: displays one pending word at a time
 * with reveal meaning, pronunciation (word + examples), Mark Learned,
 * Previous/Next, Undo, Suspend, and "I already know this word".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningScreen(
    pendingWords: List<VocabItem>,
    lastUndoWordId: String?,
    onBack: () -> Unit,
    onPronounce: (String) -> Unit,
    onMarkLearned: (String) -> Unit,
    onMarkAlreadyKnown: (String) -> Unit,
    onSuspend: (String) -> Unit,
    onUndo: (String) -> Unit
) {
    BackHandler { onBack() }
    val ext = LocalExtendedTypography.current
    var currentIndex by remember { mutableIntStateOf(0) }
    var revealed by remember(currentIndex, pendingWords.size) { mutableStateOf(false) }

    val safeIndex = currentIndex.coerceIn(0, (pendingWords.size - 1).coerceAtLeast(0))
    val word = pendingWords.getOrNull(safeIndex)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("جلسه یادگیری") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                actions = {
                    if (lastUndoWordId != null) {
                        IconButton(onClick = { onUndo(lastUndoWordId) }) {
                            Icon(Icons.Rounded.Undo, contentDescription = "واگردانی")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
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
                if (word == null) {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(RoozDimens.lg),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                        ) {
                            Icon(
                                Icons.Rounded.DoneAll,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text("تمام واژه‌های صف یادگیری تمام شدند!", style = ext.titleEmphasized, textAlign = TextAlign.Center)
                            Text(
                                "آفرین! اکنون می‌توانید به خانه برگردید یا واژه‌های قبلی را مرور کنید.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (lastUndoWordId != null) {
                                OutlinedButton(onClick = { onUndo(lastUndoWordId) }) {
                                    Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(RoozDimens.xs))
                                    Text("واگردانی آخرین اقدام")
                                }
                            }
                            Button(onClick = onBack) { Text("بازگشت به خانه") }
                        }
                    }
                    return@Column
                }

                // Progress indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "واژه ${(safeIndex + 1).toFa()} از ${pendingWords.size.toFa()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                        CefrBadge(level = word.level)
                        CategoryBadge(categoryCode = word.category)
                    }
                }
                LinearProgressIndicator(
                    progress = { (safeIndex + 1).toFloat() / pendingWords.size.coerceAtLeast(1) },
                    modifier = Modifier.fillMaxWidth()
                )

                // Word card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(RoozDimens.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        LtrTextBlock {
                            Text(
                                text = word.word,
                                style = ext.vocabWordDisplay,
                                color = MaterialTheme.colorScheme.primary,
                                textAlign = TextAlign.Center
                            )
                        }
                        if (word.phonetic.isNotBlank()) {
                            LtrTextBlock {
                                Text(
                                    text = word.phonetic,
                                    style = ext.phonetic,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (word.posFa.isNotBlank()) {
                            Text(
                                text = word.posFa,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        PronunciationIconButton(
                            onClick = { onPronounce(word.word) },
                            description = "پخش تلفظ واژه"
                        )

                        AnimatedVisibility(visible = revealed) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                            ) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = RoozDimens.sm))
                                Text(
                                    text = word.meaningFa,
                                    style = ext.headlineEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                word.examples.forEach { ex ->
                                    Card(
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(RoozDimens.sm),
                                            verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                                            ) {
                                                PronunciationIconButton(
                                                    onClick = { onPronounce(ex.en) },
                                                    description = stringResource(R.string.cd_pronounce_example)
                                                )
                                                LtrTextBlock {
                                                    Text(
                                                        text = ex.en,
                                                        style = ext.exampleEn,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                }
                                            }
                                            if (ex.fa.isNotBlank()) {
                                                Text(
                                                    text = ex.fa,
                                                    style = ext.exampleFa,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!revealed) {
                            Button(
                                onClick = { revealed = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("reveal_meaning_button")
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(RoozDimens.xs))
                                Text("نمایش معنی و مثال‌ها")
                            }
                        }
                    }
                }

                // Actions
                Button(
                    onClick = {
                        onMarkLearned(word.id)
                        revealed = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("learning_mark_learned_button")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(RoozDimens.xs))
                    Text("یاد گرفتم (شروع مرور دوره‌ای)")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    FilledTonalButton(
                        onClick = {
                            onMarkAlreadyKnown(word.id)
                            revealed = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("این واژه را بلدم")
                    }
                    OutlinedButton(
                        onClick = {
                            onSuspend(word.id)
                            revealed = false
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.PauseCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(RoozDimens.xs))
                        Text("تعلیق")
                    }
                }

                // Previous / Next navigation
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = { if (safeIndex > 0) currentIndex = safeIndex - 1 },
                        enabled = safeIndex > 0
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(RoozDimens.xs))
                        Text("قبلی")
                    }
                    TextButton(
                        onClick = { if (safeIndex < pendingWords.lastIndex) currentIndex = safeIndex + 1 },
                        enabled = safeIndex < pendingWords.lastIndex
                    ) {
                        Text("بعدی")
                        Spacer(modifier = Modifier.size(RoozDimens.xs))
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
