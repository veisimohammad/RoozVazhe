package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.RoozVazheApp

class DailyPlanWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val container = (applicationContext as RoozVazheApp).container
            val prefs = container.preferencesRepository.getPreferences()
            container.vocabularyRepository.ensureBundledWordsSeeded()
            container.vocabularyRepository.ensureDailyPlanForToday(
                dailyTarget = prefs.dailyNewWords,
                startingLevel = prefs.startingLevel
            )
            container.reminderScheduler.ensureGlobalSchedule(
                prefs = prefs,
                forceRegenerate = false
            )
            container.reminderScheduler.maybeSendReviewsDueNotification(prefs)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}
