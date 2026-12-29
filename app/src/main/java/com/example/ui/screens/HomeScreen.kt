package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.VocabItem
import com.example.domain.LearningState
import com.example.domain.TehranJalaliCalendar
import com.example.domain.toFa
import com.example.ui.MainUiState
import com.example.ui.components.CefrBadge
import com.example.ui.components.LearningStateBadge
import com.example.ui.components.LtrTextBlock
import com.example.ui.components.PronunciationIconButton
import com.example.ui.theme.LocalExtendedTypography
import com.example.ui.theme.RoozDimens

@Composable
fun HomeScreen(
    uiState: MainUiState,
    onOpenLearningSession: () -> Unit,
    onOpenReview: () -> Unit,
    onOpenWordDetail: (String) -> Unit,
    onMarkLearned: (String) -> Unit,
    onUndoLast: (String) -> Unit,
    onPronounce: (String) -> Unit,
    onOpenReminderSettings: () -> Unit
) {
    val ext = LocalExtendedTypography.current
    val todayLabel = TehranJalaliCalendar.fullPersianDate()
    val dailyTarget = uiState.preferences.dailyNewWords
    val learnedToday = uiState.learnedTodayCount
    val progressRatio = (learnedToday.toFloat() / dailyTarget.coerceAtLeast(1)).coerceIn(0f, 1f)
    val health = uiState.reminderHealth
    val reminderOk = health != null &&
        health.notificationPermissionGranted &&
        health.notificationsEnabledInSystem &&
        health.remindersEnabledInApp &&
        !health.pausedToday

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(RoozDimens.screenMargin),
        verticalArrangement = Arrangement.spacedBy(RoozDimens.cardGap),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(RoozDimens.cardGap)
            ) {
                // Header + Hero banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(20.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_study_hero),
                        contentDescription = stringResource(R.string.cd_study_hero),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.56f),
                        modifier = Modifier.fillMaxSize()
                    ) {}
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(RoozDimens.md),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = todayLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = RoozDimens.sm, vertical = RoozDimens.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                                ) {
                                    Icon(
                                        Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${uiState.stats.currentStreakDays.toFa()} روز پیاپی",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = ext.headlineEmphasized,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Text(
                                text = "برنامه روزانه به وقت تهران",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f)
                            )
                        }
                    }
                }

                // Daily progress card
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("پیشرفت امروز", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${learnedToday.toFa()} از ${dailyTarget.toFa()}",
                                style = ext.labelEmphasized,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progressRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            MiniStat(label = "در صف", value = uiState.pendingWords.size.toFa())
                            MiniStat(label = "مرور سررسید", value = uiState.dueReviewWords.size.toFa())
                            MiniStat(
                                label = "یادگرفته‌شده",
                                value = (uiState.stats.learnedCount + uiState.stats.masteredCount).toFa()
                            )
                        }
                    }
                }

                // Reminder Health pill
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (reminderOk) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenReminderSettings() }
                        .testTag("reminder_health_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = RoozDimens.md, vertical = RoozDimens.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Icon(
                            imageVector = if (reminderOk) Icons.Rounded.NotificationsActive
                            else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = if (reminderOk) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onErrorContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val title = when {
                                health == null -> "در حال بررسی وضعیت یادآورها..."
                                !health.notificationPermissionGranted || !health.notificationsEnabledInSystem ->
                                    "اعلان‌ها غیرفعال هستند (برای فعال‌سازی لمس کنید)"
                                !health.remindersEnabledInApp -> "یادآوری درون برنامه خاموش است"
                                health.pausedToday -> "یادآوری برای امروز متوقف شده است"
                                else -> "یادآوری فعال است"
                            }
                            val sub = when {
                                reminderOk && health?.nextReminderUtcMillis != null ->
                                    "نوبت بعدی: ${TehranJalaliCalendar.formatRelativeTimeFa(health.nextReminderUtcMillis)}"
                                reminderOk && uiState.pendingWords.isEmpty() ->
                                    "واژه‌ای در صف یادگیری نیست"
                                else -> health?.scheduleNoticeFa ?: "برای بررسی سلامت اعلان لمس کنید"
                            }
                            Text(
                                title,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (reminderOk) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (reminderOk) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }

                // Primary CTA buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Button(
                        onClick = onOpenLearningSession,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("start_learning_button")
                    ) {
                        Icon(Icons.Rounded.AutoStories, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("جلسه یادگیری")
                    }
                    FilledTonalButton(
                        onClick = onOpenReview,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("start_review_button")
                    ) {
                        Icon(Icons.Rounded.Quiz, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("مرور (${uiState.dueReviewWords.size.toFa()})")
                    }
                }

                // Undo shortcut if available
                uiState.lastUndoWordId?.let { undoId ->
                    val word = uiState.allWords.firstOrNull { it.id == undoId }
                    if (word != null && word.hasUndo) {
                        OutlinedButton(
                            onClick = { onUndoLast(undoId) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.size(RoozDimens.xs))
                            Text("واگردانی آخرین تغییر («${word.word}»)")
                        }
                    }
                }

                // Completion banner when all bundled words have been started
                if (uiState.dailyPlanSummary?.allBundledStarted == true && uiState.stats.newCount == 0) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(RoozDimens.md),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Text(
                                "تبریک! تمام ۵۰۰ واژه مجموعه اصلی وارد چرخه یادگیری شما شده‌اند. با مرور دوره‌ای و افزودن واژه‌های شخصی ادامه دهید.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("واژه‌های فعال امروز", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${uiState.pendingWords.size.toFa()} واژه",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (uiState.pendingWords.isEmpty()) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(RoozDimens.lg),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Text("واژه فعالی در صف نیست", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "تمام واژه‌های امروز را یاد گرفته‌اید. می‌توانید واژه‌های قبلی را مرور کنید یا واژه شخصی اضافه کنید.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(uiState.pendingWords, key = { it.id }) { item ->
                HomeWordCard(
                    item = item,
                    onClick = { onOpenWordDetail(item.id) },
                    onPronounce = { onPronounce(item.word) },
                    onLearned = { onMarkLearned(item.id) }
                )
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun HomeWordCard(
    item: VocabItem,
    onClick: () -> Unit,
    onPronounce: () -> Unit,
    onLearned: () -> Unit
) {
    val ext = LocalExtendedTypography.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .clickable { onClick() }
            .testTag("home_word_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(RoozDimens.md),
            verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
            ) {
                PronunciationIconButton(onClick = onPronounce)
                LtrTextBlock {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.word,
                            style = ext.vocabWordCard,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (item.phonetic.isNotBlank()) {
                            Text(
                                text = item.phonetic,
                                style = ext.phonetic,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                CefrBadge(level = item.level)
            }

            Text(
                text = item.meaningFa,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LearningStateBadge(state = LearningState.PENDING)
                TextButton(
                    onClick = onLearned,
                    modifier = Modifier.testTag("mark_learned_${item.id}")
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.size(RoozDimens.xs))
                    Text(stringResource(R.string.action_learned))
                }
            }
        }
    }
}
