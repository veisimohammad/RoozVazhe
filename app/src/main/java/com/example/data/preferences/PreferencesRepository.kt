package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppColorTheme
import com.example.data.model.CefrLevel
import com.example.data.model.ReviewMode
import com.example.data.model.ThemeMode
import com.example.data.model.TtsAccent
import com.example.data.model.TtsSpeed
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.roozVazheDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "roozvazhe_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val STARTING_LEVEL = stringPreferencesKey("starting_level")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val COLOR_THEME = stringPreferencesKey("color_theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val GLOBAL_TEXT_SCALE = floatPreferencesKey("global_text_scale")
        val VOCAB_TEXT_SCALE = floatPreferencesKey("vocab_text_scale")
        val EXAMPLE_TEXT_SCALE = floatPreferencesKey("example_text_scale")
        val DAILY_NEW_WORDS = intPreferencesKey("daily_new_words")
        val ACTIVE_START_MINUTES = intPreferencesKey("active_start_minutes")
        val ACTIVE_END_MINUTES = intPreferencesKey("active_end_minutes")
        val REMINDERS_PER_DAY = intPreferencesKey("reminders_per_day")
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_SOUND = booleanPreferencesKey("reminder_sound_enabled")
        val REMINDER_VIBRATION = booleanPreferencesKey("reminder_vibration_enabled")
        val PAUSED_EPOCH_DAY = longPreferencesKey("paused_for_tehran_epoch_day")
        val REVIEWS_DUE_NOTIF_ENABLED = booleanPreferencesKey("reviews_due_notif_enabled")
        val LAST_REVIEWS_DUE_NOTIF_DAY = longPreferencesKey("last_reviews_due_notif_day")
        val TTS_ACCENT = stringPreferencesKey("tts_accent")
        val TTS_SPEED = stringPreferencesKey("tts_speed")
        val ENABLED_REVIEW_MODES = stringPreferencesKey("enabled_review_modes")
        val INSTALLED_DATASET_VERSION = intPreferencesKey("installed_dataset_version")
        val BATTERY_TIP_DISMISSED = booleanPreferencesKey("battery_tip_dismissed")
        val LAST_SCHEDULE_NOTICE = stringPreferencesKey("last_schedule_notice_fa")
    }

    val preferencesFlow: Flow<UserPreferences> = context.roozVazheDataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            val modesRaw = p[Keys.ENABLED_REVIEW_MODES]
            val parsedModes = modesRaw
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.mapNotNull { code -> runCatching { ReviewMode.valueOf(code) }.getOrNull() }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: ReviewMode.entries.toSet()

            UserPreferences(
                onboardingCompleted = p[Keys.ONBOARDING_COMPLETED] ?: false,
                startingLevel = p[Keys.STARTING_LEVEL]?.let(CefrLevel::fromCode) ?: CefrLevel.A1,
                themeMode = p[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.SYSTEM,
                colorTheme = p[Keys.COLOR_THEME]?.let { runCatching { AppColorTheme.valueOf(it) }.getOrNull() }
                    ?: AppColorTheme.BLUE,
                dynamicColorEnabled = p[Keys.DYNAMIC_COLOR] ?: false,
                globalTextScale = (p[Keys.GLOBAL_TEXT_SCALE] ?: 1.0f).coerceIn(0.8f, 1.5f),
                vocabTextScale = (p[Keys.VOCAB_TEXT_SCALE] ?: 1.0f).coerceIn(0.8f, 1.5f),
                exampleTextScale = (p[Keys.EXAMPLE_TEXT_SCALE] ?: 1.0f).coerceIn(0.8f, 1.5f),
                dailyNewWords = (p[Keys.DAILY_NEW_WORDS] ?: 5).coerceIn(1, 20),
                activeStartMinutes = (p[Keys.ACTIVE_START_MINUTES] ?: (9 * 60)).coerceIn(0, 23 * 60),
                activeEndMinutes = (p[Keys.ACTIVE_END_MINUTES] ?: (21 * 60)).coerceIn(60, 23 * 60 + 59),
                remindersPerDay = (p[Keys.REMINDERS_PER_DAY] ?: 6).coerceIn(1, 12),
                remindersEnabled = p[Keys.REMINDERS_ENABLED] ?: true,
                reminderSoundEnabled = p[Keys.REMINDER_SOUND] ?: true,
                reminderVibrationEnabled = p[Keys.REMINDER_VIBRATION] ?: true,
                pausedForTehranEpochDay = p[Keys.PAUSED_EPOCH_DAY] ?: -1L,
                reviewsDueNotificationEnabled = p[Keys.REVIEWS_DUE_NOTIF_ENABLED] ?: true,
                lastReviewsDueNotifEpochDay = p[Keys.LAST_REVIEWS_DUE_NOTIF_DAY] ?: -1L,
                ttsAccent = p[Keys.TTS_ACCENT]?.let { runCatching { TtsAccent.valueOf(it) }.getOrNull() }
                    ?: TtsAccent.US,
                ttsSpeed = p[Keys.TTS_SPEED]?.let { runCatching { TtsSpeed.valueOf(it) }.getOrNull() }
                    ?: TtsSpeed.NORMAL,
                enabledReviewModes = parsedModes,
                installedDatasetVersion = p[Keys.INSTALLED_DATASET_VERSION] ?: 0,
                batteryTipDismissed = p[Keys.BATTERY_TIP_DISMISSED] ?: false,
                lastScheduleNoticeFa = p[Keys.LAST_SCHEDULE_NOTICE]
            )
        }

    suspend fun getPreferences(): UserPreferences = preferencesFlow.first()

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.roozVazheDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = done }
    }

    suspend fun setStartingLevel(level: CefrLevel) {
        context.roozVazheDataStore.edit { it[Keys.STARTING_LEVEL] = level.code }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.roozVazheDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setColorTheme(theme: AppColorTheme) {
        context.roozVazheDataStore.edit { it[Keys.COLOR_THEME] = theme.name }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.roozVazheDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setGlobalTextScale(scale: Float) {
        context.roozVazheDataStore.edit { it[Keys.GLOBAL_TEXT_SCALE] = scale.coerceIn(0.8f, 1.5f) }
    }

    suspend fun setVocabTextScale(scale: Float) {
        context.roozVazheDataStore.edit { it[Keys.VOCAB_TEXT_SCALE] = scale.coerceIn(0.8f, 1.5f) }
    }

    suspend fun setExampleTextScale(scale: Float) {
        context.roozVazheDataStore.edit { it[Keys.EXAMPLE_TEXT_SCALE] = scale.coerceIn(0.8f, 1.5f) }
    }

    suspend fun setDailyNewWords(count: Int) {
        context.roozVazheDataStore.edit { it[Keys.DAILY_NEW_WORDS] = count.coerceIn(1, 20) }
    }

    suspend fun setActiveHours(startMinutes: Int, endMinutes: Int) {
        val safeStart = startMinutes.coerceIn(0, 22 * 60 + 59)
        val safeEnd = endMinutes.coerceIn((safeStart + 30).coerceAtMost(23 * 60 + 59), 23 * 60 + 59)
        context.roozVazheDataStore.edit {
            it[Keys.ACTIVE_START_MINUTES] = safeStart
            it[Keys.ACTIVE_END_MINUTES] = safeEnd
        }
    }

    suspend fun setRemindersPerDay(count: Int) {
        context.roozVazheDataStore.edit { it[Keys.REMINDERS_PER_DAY] = count.coerceIn(1, 12) }
    }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        context.roozVazheDataStore.edit { it[Keys.REMINDERS_ENABLED] = enabled }
    }

    suspend fun setReminderSound(enabled: Boolean) {
        context.roozVazheDataStore.edit { it[Keys.REMINDER_SOUND] = enabled }
    }

    suspend fun setReminderVibration(enabled: Boolean) {
        context.roozVazheDataStore.edit { it[Keys.REMINDER_VIBRATION] = enabled }
    }

    suspend fun setPausedForDay(tehranEpochDay: Long) {
        context.roozVazheDataStore.edit { it[Keys.PAUSED_EPOCH_DAY] = tehranEpochDay }
    }

    suspend fun setReviewsDueNotificationEnabled(enabled: Boolean) {
        context.roozVazheDataStore.edit { it[Keys.REVIEWS_DUE_NOTIF_ENABLED] = enabled }
    }

    suspend fun setLastReviewsDueNotifEpochDay(epochDay: Long) {
        context.roozVazheDataStore.edit { it[Keys.LAST_REVIEWS_DUE_NOTIF_DAY] = epochDay }
    }

    suspend fun setTtsAccent(accent: TtsAccent) {
        context.roozVazheDataStore.edit { it[Keys.TTS_ACCENT] = accent.name }
    }

    suspend fun setTtsSpeed(speed: TtsSpeed) {
        context.roozVazheDataStore.edit { it[Keys.TTS_SPEED] = speed.name }
    }

    suspend fun setEnabledReviewModes(modes: Set<ReviewMode>) {
        if (modes.isEmpty()) return
        context.roozVazheDataStore.edit {
            it[Keys.ENABLED_REVIEW_MODES] = modes.joinToString(",") { m -> m.name }
        }
    }

    suspend fun setInstalledDatasetVersion(version: Int) {
        context.roozVazheDataStore.edit { it[Keys.INSTALLED_DATASET_VERSION] = version }
    }

    suspend fun setLastScheduleNotice(noticeFa: String?) {
        context.roozVazheDataStore.edit {
            if (noticeFa.isNullOrBlank()) it.remove(Keys.LAST_SCHEDULE_NOTICE)
            else it[Keys.LAST_SCHEDULE_NOTICE] = noticeFa
        }
    }

    suspend fun restoreFromBackup(prefs: UserPreferences) {
        context.roozVazheDataStore.edit {
            it[Keys.STARTING_LEVEL] = prefs.startingLevel.code
            it[Keys.THEME_MODE] = prefs.themeMode.name
            it[Keys.COLOR_THEME] = prefs.colorTheme.name
            it[Keys.DYNAMIC_COLOR] = prefs.dynamicColorEnabled
            it[Keys.GLOBAL_TEXT_SCALE] = prefs.globalTextScale.coerceIn(0.8f, 1.5f)
            it[Keys.VOCAB_TEXT_SCALE] = prefs.vocabTextScale.coerceIn(0.8f, 1.5f)
            it[Keys.EXAMPLE_TEXT_SCALE] = prefs.exampleTextScale.coerceIn(0.8f, 1.5f)
            it[Keys.DAILY_NEW_WORDS] = prefs.dailyNewWords.coerceIn(1, 20)
            it[Keys.ACTIVE_START_MINUTES] = prefs.activeStartMinutes.coerceIn(0, 23 * 60)
            it[Keys.ACTIVE_END_MINUTES] = prefs.activeEndMinutes.coerceIn(60, 23 * 60 + 59)
            it[Keys.REMINDERS_PER_DAY] = prefs.remindersPerDay.coerceIn(1, 12)
            it[Keys.REMINDERS_ENABLED] = prefs.remindersEnabled
            it[Keys.REMINDER_SOUND] = prefs.reminderSoundEnabled
            it[Keys.REMINDER_VIBRATION] = prefs.reminderVibrationEnabled
            it[Keys.REVIEWS_DUE_NOTIF_ENABLED] = prefs.reviewsDueNotificationEnabled
            it[Keys.TTS_ACCENT] = prefs.ttsAccent.name
            it[Keys.TTS_SPEED] = prefs.ttsSpeed.name
            it[Keys.ENABLED_REVIEW_MODES] = prefs.enabledReviewModes.joinToString(",") { m -> m.name }
        }
    }

    suspend fun resetToDefaults() {
        context.roozVazheDataStore.edit { prefs ->
            val datasetVer = prefs[Keys.INSTALLED_DATASET_VERSION] ?: 0
            prefs.clear()
            prefs[Keys.INSTALLED_DATASET_VERSION] = datasetVer
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
    }
}
