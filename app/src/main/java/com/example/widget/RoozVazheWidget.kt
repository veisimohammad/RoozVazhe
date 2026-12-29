package com.example.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import com.example.MainActivity
import com.example.RoozVazheApp
import com.example.data.model.VocabItem
import com.example.domain.LearningState
import com.example.domain.TehranJalaliCalendar
import com.example.domain.toFa

private val WORD_ID_PARAM = ActionParameters.Key<String>("word_id")

data class WidgetSnapshot(
    val activeWord: VocabItem?,
    val pendingCount: Int,
    val learnedTodayCount: Int,
    val dailyTarget: Int
)

class RoozVazheWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadSnapshot(context)
        provideContent {
            GlanceTheme {
                WidgetContent(snapshot)
            }
        }
    }

    private suspend fun loadSnapshot(context: Context): WidgetSnapshot {
        val app = context.applicationContext as RoozVazheApp
        val container = app.container
        val prefs = container.preferencesRepository.getPreferences()
        val items = container.vocabularyRepository.getAllVocabItemsOnce()
        val today = TehranJalaliCalendar.tehranEpochDay()
        val pending = items.filter { it.state == LearningState.PENDING }
        val learnedToday = items.count {
            it.learnedAtUtcMillis != null && TehranJalaliCalendar.tehranEpochDay(it.learnedAtUtcMillis) == today
        }
        val active = pending.minByOrNull { it.lastRemindedUtcMillis ?: 0L }
        return WidgetSnapshot(
            activeWord = active,
            pendingCount = pending.size,
            learnedTodayCount = learnedToday,
            dailyTarget = prefs.dailyNewWords
        )
    }

    @Composable
    private fun WidgetContent(snapshot: WidgetSnapshot) {
        val word = snapshot.activeWord
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(GlanceTheme.colors.surface)
                .cornerRadius(20.dp)
                .padding(14.dp)
                .clickable(actionStartActivity<MainActivity>()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "روزواژه • پیشرفت امروز: ${snapshot.learnedTodayCount.toFa()}/${snapshot.dailyTarget.toFa()}",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Right
                    )
                )
            }

            Spacer(modifier = GlanceModifier.height(6.dp))

            if (word != null) {
                Text(
                    text = word.word,
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
                if (word.phonetic.isNotBlank()) {
                    Text(
                        text = word.phonetic,
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    )
                }
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = word.meaningFa,
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurface,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                )
                Spacer(modifier = GlanceModifier.height(10.dp))
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Button(
                        text = "یاد گرفتم",
                        onClick = actionRunCallback<MarkLearnedWidgetAction>(
                            actionParametersOf(WORD_ID_PARAM to word.id)
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Text(
                        text = "${snapshot.pendingCount.toFa()} در صف",
                        style = TextStyle(
                            color = GlanceTheme.colors.onSurfaceVariant,
                            fontSize = 11.sp
                        ),
                        modifier = GlanceModifier.padding(top = 10.dp)
                    )
                }
            } else {
                Text(
                    text = "آفرین! واژه فعالی باقی نمانده",
                    style = TextStyle(
                        color = GlanceTheme.colors.primary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
                Text(
                    text = "برای مرور واژه‌های قبلی وارد برنامه شوید",
                    style = TextStyle(
                        color = GlanceTheme.colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                )
            }
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching {
                RoozVazheWidget().updateAll(context.applicationContext)
            }
        }
    }
}

class MarkLearnedWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val wordId = parameters[WORD_ID_PARAM] ?: return
        val container = (context.applicationContext as RoozVazheApp).container
        container.vocabularyRepository.markLearned(wordId)
        container.reminderScheduler.cancelSnoozeForWord(wordId)
        RoozVazheWidget().update(context, glanceId)
    }
}
