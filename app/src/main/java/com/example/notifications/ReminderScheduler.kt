package com.example.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import com.example.data.db.ReminderRecordEntity
import com.example.data.db.WordDao
import com.example.data.model.UserPreferences
import com.example.data.model.VocabItem
import com.example.data.preferences.PreferencesRepository
import com.example.domain.LearningStateMachine
import com.example.domain.TehranJalaliCalendar
import com.example.domain.toFa
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

data class ReminderHealthSnapshot(
    val notificationPermissionGranted: Boolean,
    val notificationsEnabledInSystem: Boolean,
    val exactAlarmAllowed: Boolean,
    val remindersEnabledInApp: Boolean,
    val pausedToday: Boolean,
    val nextReminderUtcMillis: Long?,
    val pendingWordCount: Int,
    val scheduleNoticeFa: String?
)

/**
 * Global reminder scheduler anchored to Asia/Tehran active hours.
 * Rules enforced:
 * - Global daily count (default 6), NOT multiplied per word.
 * - Minimum 45-minute spacing between regular notifications.
 * - Does not regenerate today's schedule on ordinary app restart.
 * - "Later" snooze is exempt from 45-min spacing & 6/day limit, allowed once per chain.
 * - Separate "reviews due" notification: max 1 per Tehran day, own toggle.
 */
class ReminderScheduler(
    private val context: Context,
    private val dao: WordDao,
    private val preferencesRepository: PreferencesRepository
) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val vocabChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                appContext.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = appContext.getString(R.string.notif_channel_desc)
                enableVibration(true)
                setSound(soundUri, audioAttrs)
            }

            val silentChannel = NotificationChannel(
                CHANNEL_REMINDERS_SILENT,
                "یادآوری بی‌صدا",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "یادآوری واژگان بدون صدا"
                enableVibration(false)
                setSound(null, null)
            }

            val reviewsChannel = NotificationChannel(
                CHANNEL_REVIEWS_DUE,
                "یادآوری مرورهای سررسید",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "حداکثر یک اعلان روزانه هنگام وجود واژه‌های نیازمند مرور"
                enableVibration(true)
            }

            notificationManager.createNotificationChannel(vocabChannel)
            notificationManager.createNotificationChannel(silentChannel)
            notificationManager.createNotificationChannel(reviewsChannel)
        }
    }

    fun ensurePeriodicWorkWatchdog() {
        val request = PeriodicWorkRequestBuilder<DailyPlanWorker>(6, TimeUnit.HOURS).build()
        WorkManager.getInstance(appContext).enqueueUniquePeriodicWork(
            WORK_DAILY_PLAN,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun areSystemNotificationsEnabled(): Boolean = notificationManager.areNotificationsEnabled()

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    suspend fun getReminderHealth(nowUtcMillis: Long = System.currentTimeMillis()): ReminderHealthSnapshot =
        withContext(Dispatchers.IO) {
            val prefs = preferencesRepository.getPreferences()
            val today = TehranJalaliCalendar.tehranEpochDay(nowUtcMillis)
            val upcoming = dao.getUpcomingReminders(nowUtcMillis)
            ReminderHealthSnapshot(
                notificationPermissionGranted = hasNotificationPermission(),
                notificationsEnabledInSystem = areSystemNotificationsEnabled(),
                exactAlarmAllowed = canScheduleExactAlarms(),
                remindersEnabledInApp = prefs.remindersEnabled,
                pausedToday = prefs.pausedForTehranEpochDay == today,
                nextReminderUtcMillis = upcoming.firstOrNull()?.triggerAtUtcMillis,
                pendingWordCount = dao.getPendingCount(),
                scheduleNoticeFa = prefs.lastScheduleNoticeFa
            )
        }

    /**
     * Ensures today has a valid global schedule without overwriting an already active schedule
     * on normal app restarts. Pass forceRegenerate = true only when user edits reminder settings,
     * timezone/clock changes, or after device reboot.
     */
    suspend fun ensureGlobalSchedule(
        prefs: UserPreferences,
        forceRegenerate: Boolean = false,
        nowUtcMillis: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        ensureNotificationChannels()
        val today = TehranJalaliCalendar.tehranEpochDay(nowUtcMillis)

        if (!prefs.remindersEnabled || prefs.pausedForTehranEpochDay == today) {
            cancelAllRegularReminders()
            return@withContext
        }

        val pendingCount = dao.getPendingCount()
        if (pendingCount == 0) {
            cancelAllRegularReminders()
            return@withContext
        }

        val existingToday = dao.getReminderRecordsForDay(today).filter { !it.isSnooze }
        if (existingToday.isNotEmpty() && !forceRegenerate) {
            // Re-register OS alarms for any undelivered future slots without shifting times
            val upcomingToday = existingToday.filter { !it.delivered && it.triggerAtUtcMillis > nowUtcMillis + 5_000L }
            upcomingToday.forEach { scheduleAlarm(it) }
            return@withContext
        }

        cancelAllRegularReminders()
        dao.deleteUndeliveredRegularForDay(today)

        val todayPlan = LearningStateMachine.computeGlobalReminderSlots(
            baseUtcMillis = nowUtcMillis,
            dayOffset = 0,
            startMinutes = prefs.activeStartMinutes,
            endMinutes = prefs.activeEndMinutes,
            requestedCount = prefs.remindersPerDay,
            minFutureUtcMillis = nowUtcMillis + 60_000L
        )

        val notice = if (todayPlan.reducedDueToWindow) {
            "به دلیل کوتاه بودن بازه ساعات فعال و رعایت فاصله حداقل ۴۵ دقیقه‌ای، تعداد یادآوری‌های روزانه به ${todayPlan.effectiveCount.toFa()} نوبت کاهش یافت."
        } else {
            null
        }
        preferencesRepository.setLastScheduleNotice(notice)

        val baseCode = ((today % 10_000L).toInt() * 100) + 1
        val newRecords = mutableListOf<ReminderRecordEntity>()
        todayPlan.slotTimestampsUtc.forEachIndexed { idx, ts ->
            val rec = ReminderRecordEntity(
                requestCode = baseCode + idx,
                triggerAtUtcMillis = ts,
                tehranEpochDay = today,
                delivered = false,
                isSnooze = false,
                snoozeWordId = null,
                deliveredWordId = null,
                laterUsed = false
            )
            newRecords.add(rec)
            scheduleAlarm(rec)
        }

        // Also schedule tomorrow's first slots so day rollover works smoothly even without opening app
        val tomorrow = today + 1
        dao.deleteUndeliveredRegularForDay(tomorrow)
        val tomorrowPlan = LearningStateMachine.computeGlobalReminderSlots(
            baseUtcMillis = nowUtcMillis,
            dayOffset = 1,
            startMinutes = prefs.activeStartMinutes,
            endMinutes = prefs.activeEndMinutes,
            requestedCount = prefs.remindersPerDay,
            minFutureUtcMillis = nowUtcMillis + 60_000L
        )
        val tomorrowBaseCode = ((tomorrow % 10_000L).toInt() * 100) + 1
        tomorrowPlan.slotTimestampsUtc.forEachIndexed { idx, ts ->
            val rec = ReminderRecordEntity(
                requestCode = tomorrowBaseCode + idx,
                triggerAtUtcMillis = ts,
                tehranEpochDay = tomorrow,
                delivered = false,
                isSnooze = false,
                snoozeWordId = null,
                deliveredWordId = null,
                laterUsed = false
            )
            newRecords.add(rec)
            scheduleAlarm(rec)
        }

        if (newRecords.isNotEmpty()) {
            dao.upsertReminderRecords(newRecords)
        }
    }

    /**
     * Schedules a single-use "Later" snooze notification exempt from the 45-min spacing
     * and daily cap. Sets laterUsed = true so it cannot be snoozed again in this chain.
     */
    suspend fun scheduleLaterSnooze(
        wordId: String,
        prefs: UserPreferences,
        nowUtcMillis: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        val triggerAt = LearningStateMachine.computeLaterSnoozeUtcMillis(
            nowUtcMillis = nowUtcMillis,
            startMinutes = prefs.activeStartMinutes,
            endMinutes = prefs.activeEndMinutes
        )
        val requestCode = SNOOZE_CODE_BASE + (wordId.hashCode() and 0x0FFF)
        dao.deletePendingSnoozeForWord(wordId)
        val snoozeRecord = ReminderRecordEntity(
            requestCode = requestCode,
            triggerAtUtcMillis = triggerAt,
            tehranEpochDay = TehranJalaliCalendar.tehranEpochDay(triggerAt),
            delivered = false,
            isSnooze = true,
            snoozeWordId = wordId,
            deliveredWordId = null,
            laterUsed = true
        )
        dao.upsertReminderRecord(snoozeRecord)
        scheduleAlarm(snoozeRecord)
    }

    suspend fun cancelSnoozeForWord(wordId: String) = withContext(Dispatchers.IO) {
        val requestCode = SNOOZE_CODE_BASE + (wordId.hashCode() and 0x0FFF)
        cancelAlarm(requestCode)
        dao.deletePendingSnoozeForWord(wordId)
        notificationManager.cancel(wordId.hashCode())
    }

    suspend fun cancelAllRegularReminders() = withContext(Dispatchers.IO) {
        val existing = dao.getPendingRegularReminders()
        existing.forEach { cancelAlarm(it.requestCode) }
    }

    fun showVocabNotification(
        item: VocabItem,
        requestCode: Int,
        laterUsed: Boolean,
        prefs: UserPreferences
    ) {
        ensureNotificationChannels()
        if (!hasNotificationPermission()) return

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_WORD_ID, item.id)
        }
        val openPi = PendingIntent.getActivity(
            appContext,
            item.id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notifId = item.id.hashCode()
        val learnedPi = actionPendingIntent(
            action = ACTION_LEARNED,
            wordId = item.id,
            wordText = item.word,
            notifId = notifId,
            requestCode = notifId + 1
        )
        val pronouncePi = actionPendingIntent(
            action = ACTION_PRONOUNCE,
            wordId = item.id,
            wordText = item.word,
            notifId = notifId,
            requestCode = notifId + 3
        )

        val firstEx = item.examples.firstOrNull()
        val bigText = buildString {
            append(item.meaningFa)
            if (firstEx != null && firstEx.en.isNotBlank()) {
                append("\n")
                append(firstEx.en)
                if (firstEx.fa.isNotBlank()) {
                    append("\n")
                    append(firstEx.fa)
                }
            }
        }

        val channelId = if (prefs.reminderSoundEnabled) CHANNEL_REMINDERS else CHANNEL_REMINDERS_SILENT
        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_roozvazhe)
            .setContentTitle("${item.word} (${item.level})")
            .setContentText(item.meaningFa)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(if (prefs.reminderSoundEnabled) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .addAction(0, appContext.getString(R.string.notif_action_learned), learnedPi)

        // Clarified rule: "Later" allowed only ONCE per notification chain
        if (!laterUsed) {
            val laterPi = actionPendingIntent(
                action = ACTION_LATER,
                wordId = item.id,
                wordText = item.word,
                notifId = notifId,
                requestCode = notifId + 2
            )
            builder.addAction(0, appContext.getString(R.string.notif_action_later), laterPi)
        }

        builder.addAction(0, appContext.getString(R.string.notif_action_pronounce), pronouncePi)

        if (!prefs.reminderVibrationEnabled) {
            builder.setVibrate(longArrayOf(0L))
        }

        notificationManager.notify(notifId, builder.build())
    }

    /**
     * Separate daily notification when reviews are due.
     * Strictly limited to AT MOST ONE per Asia/Tehran learning day.
     */
    suspend fun maybeSendReviewsDueNotification(
        prefs: UserPreferences,
        nowUtcMillis: Long = System.currentTimeMillis()
    ) = withContext(Dispatchers.IO) {
        if (!prefs.reviewsDueNotificationEnabled) return@withContext
        if (!hasNotificationPermission()) return@withContext
        val today = TehranJalaliCalendar.tehranEpochDay(nowUtcMillis)
        if (prefs.pausedForTehranEpochDay == today) return@withContext
        if (prefs.lastReviewsDueNotifEpochDay == today) return@withContext

        val minuteOfDay = TehranJalaliCalendar.tehranMinuteOfDay(nowUtcMillis)
        if (minuteOfDay !in prefs.activeStartMinutes..prefs.activeEndMinutes) return@withContext

        val dueCount = dao.getDueReviewCount(today)
        if (dueCount <= 0) return@withContext

        ensureNotificationChannels()
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_REVIEW, true)
        }
        val pi = PendingIntent.getActivity(
            appContext,
            REVIEWS_DUE_NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, CHANNEL_REVIEWS_DUE)
            .setSmallIcon(R.drawable.ic_stat_roozvazhe)
            .setContentTitle("زمان مرور واژه‌ها")
            .setContentText("${dueCount.toFa()} واژه برای مرور امروز آماده است.")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        notificationManager.notify(REVIEWS_DUE_NOTIF_ID, notification)
        preferencesRepository.setLastReviewsDueNotifEpochDay(today)
    }

    fun sendTestNotification(prefs: UserPreferences): Boolean {
        ensureNotificationChannels()
        if (!hasNotificationPermission()) return false
        val channelId = if (prefs.reminderSoundEnabled) CHANNEL_REMINDERS else CHANNEL_REMINDERS_SILENT
        val openIntent = Intent(appContext, MainActivity::class.java)
        val pi = PendingIntent.getActivity(
            appContext,
            TEST_NOTIF_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_roozvazhe)
            .setContentTitle("روزواژه — اعلان آزمایشی")
            .setContentText("اعلان‌ها فعال هستند و آماده یادآوری واژگان‌اند.")
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        notificationManager.notify(TEST_NOTIF_ID, notif)
        return true
    }

    private fun scheduleAlarm(record: ReminderRecordEntity) {
        val intent = Intent(appContext, ReminderAlarmReceiver::class.java).apply {
            putExtra(EXTRA_REQUEST_CODE, record.requestCode)
        }
        val pi = PendingIntent.getBroadcast(
            appContext,
            record.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            if (canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    record.triggerAtUtcMillis,
                    pi
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    record.triggerAtUtcMillis,
                    pi
                )
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                record.triggerAtUtcMillis,
                pi
            )
        }
    }

    private fun cancelAlarm(requestCode: Int) {
        val intent = Intent(appContext, ReminderAlarmReceiver::class.java)
        val pi = PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
        }
    }

    private fun actionPendingIntent(
        action: String,
        wordId: String,
        wordText: String,
        notifId: Int,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(appContext, NotificationActionReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_WORD_ID, wordId)
            putExtra(EXTRA_WORD_TEXT, wordText)
            putExtra(EXTRA_NOTIF_ID, notifId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_REMINDERS = "roozvazhe_vocab_reminders_v2"
        const val CHANNEL_REMINDERS_SILENT = "roozvazhe_vocab_reminders_silent_v2"
        const val CHANNEL_REVIEWS_DUE = "roozvazhe_reviews_due_v2"
        const val WORK_DAILY_PLAN = "roozvazhe_daily_plan_watchdog_v2"

        const val ACTION_LEARNED = "com.example.roozvazhe.ACTION_LEARNED"
        const val ACTION_LATER = "com.example.roozvazhe.ACTION_LATER"
        const val ACTION_PRONOUNCE = "com.example.roozvazhe.ACTION_PRONOUNCE"

        const val EXTRA_REQUEST_CODE = "extra_request_code"
        const val EXTRA_WORD_ID = "extra_word_id"
        const val EXTRA_WORD_TEXT = "extra_word_text"
        const val EXTRA_NOTIF_ID = "extra_notif_id"
        const val EXTRA_OPEN_WORD_ID = "extra_open_word_id"
        const val EXTRA_OPEN_REVIEW = "extra_open_review"

        private const val SNOOZE_CODE_BASE = 800_000
        private const val REVIEWS_DUE_NOTIF_ID = 900_001
        private const val TEST_NOTIF_ID = 900_002
    }
}
