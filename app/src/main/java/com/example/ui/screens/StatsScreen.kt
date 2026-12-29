package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.data.repository.DailyActivityPoint
import com.example.data.repository.VocabularyStatsSnapshot
import com.example.domain.toFa
import com.example.ui.components.LtrTextBlock
import com.example.ui.theme.LocalExtendedTypography
import com.example.ui.theme.RoozDimens

@Composable
fun StatsScreen(
    stats: VocabularyStatsSnapshot,
    onOpenWordDetail: (String) -> Unit
) {
    val ext = LocalExtendedTypography.current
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
            Text("آمار و پیشرفت", style = ext.headlineEmphasized)

            // Streak & Accuracy hero row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)
            ) {
                StatCard("زنجیره فعلی", "${stats.currentStreakDays.toFa()} روز", Modifier.weight(1f))
                StatCard("بهترین زنجیره", "${stats.bestStreakDays.toFa()} روز", Modifier.weight(1f))
                StatCard("دقت مرور", "${stats.accuracyPercent.toFa()}٪", Modifier.weight(1f))
            }

            // Full state distribution
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Text("توزیع وضعیت واژه‌ها (کل: ${stats.totalWords.toFa()})", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StateMini("جدید", stats.newCount)
                        StateMini("در صف", stats.pendingCount)
                        StateMini("یادگرفته", stats.learnedCount)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StateMini("مسلط", stats.masteredCount)
                        StateMini("معلق", stats.suspendedCount)
                        StateMini("مرور سررسید", stats.dueReviewCount)
                    }
                }
            }

            // Weekly Activity Bar Chart
            ActivityChartCard(
                title = "فعالیت ۷ روز اخیر (تهران)",
                points = stats.weeklyActivity,
                showEveryLabel = true
            )

            // Monthly Activity Bar Chart
            ActivityChartCard(
                title = "فعالیت ۳۰ روز اخیر (تهران)",
                points = stats.monthlyActivity,
                showEveryLabel = false
            )

            // CEFR Level Progress
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Text("پیشرفت به تفکیک سطح CEFR", style = MaterialTheme.typography.titleSmall)
                    stats.levelBreakdown.forEach { lp ->
                        val ratio = if (lp.total == 0) 0f else lp.learnedOrMastered.toFloat() / lp.total
                        Column(verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(lp.level.labelFa, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${lp.learnedOrMastered.toFa()} / ${lp.total.toFa()}",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            )
                        }
                    }
                }
            }

            // Hardest words
            if (stats.hardestWords.isNotEmpty()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(RoozDimens.md),
                        verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                    ) {
                        Text("دشوارترین واژه‌ها", style = MaterialTheme.typography.titleSmall)
                        stats.hardestWords.forEach { w ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenWordDetail(w.id) }
                                    .padding(vertical = RoozDimens.xs),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LtrTextBlock {
                                    Text(w.word, style = ext.vocabWordCompact, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(
                                    "خطا: ${w.totalWrong.toFa()} • صحیح: ${w.totalCorrect.toFa()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error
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
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    val ext = LocalExtendedTypography.current
    Card(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(RoozDimens.sm),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = ext.statNumber, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StateMini(label: String, count: Int) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(count.toFa(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ActivityChartCard(
    title: String,
    points: List<DailyActivityPoint>,
    showEveryLabel: Boolean
) {
    val maxVal = (points.maxOfOrNull { it.learnedCount + it.reviewCount } ?: 1).coerceAtLeast(1)
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(RoozDimens.md),
            verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(110.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                points.forEach { p ->
                    val total = p.learnedCount + p.reviewCount
                    val frac = if (total == 0) 0.06f else (total.toFloat() / maxVal).coerceIn(0.1f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((96 * frac).dp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(
                                if (total > 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                    )
                }
            }
            if (showEveryLabel) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    points.forEach { p ->
                        Text(
                            text = p.labelFa.take(6),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        points.firstOrNull()?.labelFa.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        points.lastOrNull()?.labelFa.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
