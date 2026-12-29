package com.example

import android.content.Context
import com.example.data.backup.BackupManager
import com.example.data.db.AppDatabase
import com.example.data.preferences.PreferencesRepository
import com.example.data.repository.VocabularyRepository
import com.example.notifications.ReminderScheduler
import com.example.tts.PronunciationManager
import com.example.widget.RoozVazheWidget

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val preferencesRepository: PreferencesRepository = PreferencesRepository(appContext)
    val vocabularyRepository: VocabularyRepository = VocabularyRepository(
        context = appContext,
        database = database,
        preferencesRepository = preferencesRepository,
        onWidgetRefreshRequested = { refreshWidgets() }
    )
    val backupManager: BackupManager = BackupManager(
        context = appContext,
        database = database,
        preferencesRepository = preferencesRepository,
        onWidgetRefreshRequested = { refreshWidgets() }
    )
    val reminderScheduler: ReminderScheduler = ReminderScheduler(
        context = appContext,
        dao = database.wordDao(),
        preferencesRepository = preferencesRepository
    )
    val pronunciationManager: PronunciationManager = PronunciationManager(appContext)

    suspend fun refreshWidgets() {
        RoozVazheWidget.refreshAll(appContext)
    }
}
