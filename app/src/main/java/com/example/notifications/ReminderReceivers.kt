package com.example.notifications

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.RoozVazheApp
import com.example.domain.LearningState
import com.example.domain.LearningStateMachine
import com.example.domain.LearningStateRecord
import com.example.domain.TehranJalaliCalendar
import com.example.tts.PronunciationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Dynamically selects an eligible PENDING word at actual delivery time.
 * Excludes NEW, LEARNED, MASTERED, and SUSPENDED words strictly.
 */
class ReminderAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val requestCode = intent.getIntExtra(ReminderScheduler.EXTRA_REQUEST_CODE, -1)
        if (requestCode == -1) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = (context.applicationContext as RoozVazheApp).container
                val dao = container.database.wordDao()
                val prefs = container.preferencesRepository.getPreferences()
                val now = System.currentTimeMillis()
                val today = TehranJalaliCalendar.tehranEpochDay(now)

                if (!prefs.remindersEnabled || prefs.pausedForTehranEpochDay == today) return@launch
                val record = dao.getReminderByCode(requestCode) ?: return@launch

                val targetWordId: String? = if (record.isSnooze && !record.snoozeWordId.isNullOrBlank()) {
                    // Recheck state of snoozed word before displaying
                    val snoozedProg = dao.getProgress(record.snoozeWordId)
                    if (snoozedProg?.state == LearningState.PENDING.dbValue) record.snoozeWordId else null
                } else {
                    val candidates = dao.getPendingProgress().map { p ->
                        LearningStateRecord(
                            wordId = p.wordId,
                            state = LearningState.fromDb(p.state),
                            srsStage = p.srsStage,
                            lastRemindedUtcMillis = p.lastRemindedUtcMillis
                        )
                    }
                    LearningStateMachine.selectNextNotificationWord(candidates)?.wordId
                }

                if (targetWordId != null) {
                    val item = container.vocabularyRepository.getVocabItemById(targetWordId)
                    if (item != null && item.state == LearningState.PENDING) {
                        dao.markReminderDelivered(requestCode, targetWordId)
                        container.vocabularyRepository.markWordReminded(targetWordId, now)
                        container.reminderScheduler.showVocabNotification(
                            item = item,
                            requestCode = requestCode,
                            laterUsed = record.laterUsed,
                            prefs = prefs
                        )
                    }
                } else {
                    dao.markReminderDelivered(requestCode, "")
                }

                // Also evaluate separate once-per-day reviews-due notification
                container.reminderScheduler.maybeSendReviewsDueNotification(prefs, now)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val wordId = intent.getStringExtra(ReminderScheduler.EXTRA_WORD_ID) ?: return
        val wordText = intent.getStringExtra(ReminderScheduler.EXTRA_WORD_TEXT).orEmpty()
        val notifId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIF_ID, wordId.hashCode())
        val appContext = context.applicationContext
        val container = (appContext as RoozVazheApp).container
        val notificationManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        when (action) {
            ReminderScheduler.ACTION_LEARNED -> {
                notificationManager.cancel(notifId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        container.vocabularyRepository.markLearned(wordId)
                        container.reminderScheduler.cancelSnoozeForWord(wordId)
                        // If no pending words remain, cancel remaining regular reminders
                        val prefs = container.preferencesRepository.getPreferences()
                        if (container.database.wordDao().getPendingCount() == 0) {
                            container.reminderScheduler.cancelAllRegularReminders()
                        } else {
                            container.reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = false)
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ReminderScheduler.ACTION_LATER -> {
                notificationManager.cancel(notifId)
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val prefs = container.preferencesRepository.getPreferences()
                        container.reminderScheduler.scheduleLaterSnooze(wordId, prefs)
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            ReminderScheduler.ACTION_PRONOUNCE -> {
                if (wordText.isBlank()) return
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    val prefs = container.preferencesRepository.getPreferences()
                    PronunciationManager.speakOneShot(
                        context = appContext,
                        text = wordText,
                        accent = prefs.ttsAccent,
                        speed = prefs.ttsSpeed
                    ) {
                        pendingResult.finish()
                    }
                }
            }
        }
    }
}

class BootAndTimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = (context.applicationContext as RoozVazheApp).container
                val prefs = container.preferencesRepository.getPreferences()
                container.vocabularyRepository.ensureBundledWordsSeeded()
                container.vocabularyRepository.ensureDailyPlanForToday(
                    dailyTarget = prefs.dailyNewWords,
                    startingLevel = prefs.startingLevel
                )
                container.reminderScheduler.ensurePeriodicWorkWatchdog()
                container.reminderScheduler.ensureGlobalSchedule(
                    prefs = prefs,
                    forceRegenerate = true
                )
                container.refreshWidgets()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
