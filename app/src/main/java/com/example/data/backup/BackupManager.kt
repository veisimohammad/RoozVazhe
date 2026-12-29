package com.example.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.example.data.db.AppDatabase
import com.example.data.db.CustomWordEntity
import com.example.data.db.DailyAssignmentEntity
import com.example.data.db.ExampleEntity
import com.example.data.db.FavoriteEntity
import com.example.data.db.LearningProgressEntity
import com.example.data.db.PersonalNoteEntity
import com.example.data.db.ReviewHistoryEntity
import com.example.data.model.AppColorTheme
import com.example.data.model.CefrLevel
import com.example.data.model.ReviewMode
import com.example.data.model.ThemeMode
import com.example.data.model.TtsAccent
import com.example.data.model.TtsSpeed
import com.example.data.model.UserPreferences
import com.example.data.model.VocabCategory
import com.example.data.model.VocabDatasetConfig
import com.example.data.preferences.PreferencesRepository
import com.example.domain.LearningState
import com.example.domain.PersianSearchNormalizer
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class BackupRestoreMode(val labelFa: String) {
    MERGE("ادغام با اطلاعات فعلی"),
    REPLACE("جایگزینی کامل اطلاعات کاربر")
}

@JsonClass(generateAdapter = true)
data class BackupPayload(
    val appId: String = BACKUP_APP_ID,
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val datasetVersion: Int = VocabDatasetConfig.CURRENT_DATASET_VERSION,
    val exportedAtUtcMillis: Long,
    val customWords: List<BackupCustomWord> = emptyList(),
    val progress: List<BackupProgress> = emptyList(),
    val dailyAssignments: List<BackupDailyAssignment> = emptyList(),
    val reviewHistory: List<BackupReviewHistory> = emptyList(),
    val favorites: List<BackupFavorite> = emptyList(),
    val notes: List<BackupNote> = emptyList(),
    val settings: BackupSettings? = null
) {
    companion object {
        const val BACKUP_APP_ID = "roozvazhe"
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

@JsonClass(generateAdapter = true)
data class BackupExample(val en: String, val fa: String)

@JsonClass(generateAdapter = true)
data class BackupCustomWord(
    val id: String,
    val word: String,
    val meaningFa: String,
    val phonetic: String = "",
    val posFa: String = "",
    val category: String = VocabCategory.DAILY.code,
    val level: String = CefrLevel.A1.code,
    val createdAtUtcMillis: Long = 0L,
    val examples: List<BackupExample> = emptyList()
)

@JsonClass(generateAdapter = true)
data class BackupProgress(
    val wordId: String,
    val isCustom: Boolean,
    val state: String,
    val srsStage: Int = 0,
    val nextReviewEpochDay: Long? = null,
    val learnedAtUtcMillis: Long? = null,
    val lastReviewedUtcMillis: Long? = null,
    val lastRemindedUtcMillis: Long? = null,
    val totalCorrect: Int = 0,
    val totalWrong: Int = 0,
    val preSuspendState: String? = null,
    val preSuspendStage: Int? = null,
    val preSuspendNextReviewEpochDay: Long? = null
)

@JsonClass(generateAdapter = true)
data class BackupDailyAssignment(
    val tehranEpochDay: Long,
    val wordId: String,
    val isCustom: Boolean,
    val assignedAtUtcMillis: Long
)

@JsonClass(generateAdapter = true)
data class BackupReviewHistory(
    val wordId: String,
    val isCustom: Boolean,
    val tehranEpochDay: Long,
    val reviewedAtUtcMillis: Long,
    val reviewMode: String,
    val isCorrect: Boolean,
    val previousStage: Int,
    val newStage: Int
)

@JsonClass(generateAdapter = true)
data class BackupFavorite(
    val wordId: String,
    val isCustom: Boolean,
    val addedAtUtcMillis: Long
)

@JsonClass(generateAdapter = true)
data class BackupNote(
    val wordId: String,
    val isCustom: Boolean,
    val noteText: String,
    val updatedAtUtcMillis: Long
)

@JsonClass(generateAdapter = true)
data class BackupSettings(
    val startingLevel: String,
    val themeMode: String,
    val colorTheme: String,
    val dynamicColorEnabled: Boolean,
    val globalTextScale: Float,
    val vocabTextScale: Float,
    val exampleTextScale: Float,
    val dailyNewWords: Int,
    val activeStartMinutes: Int,
    val activeEndMinutes: Int,
    val remindersPerDay: Int,
    val remindersEnabled: Boolean,
    val reminderSoundEnabled: Boolean,
    val reminderVibrationEnabled: Boolean,
    val reviewsDueNotificationEnabled: Boolean,
    val ttsAccent: String,
    val ttsSpeed: String,
    val enabledReviewModes: List<String>
)

sealed class BackupResult {
    data class ExportSuccess(val itemsCount: Int) : BackupResult()
    data class ImportSuccess(
        val customWordsRestored: Int,
        val progressRestored: Int,
        val notesRestored: Int
    ) : BackupResult()
    data class Failure(val messageFa: String) : BackupResult()
}

/**
 * Offline JSON backup & restore engine using Android SAF URIs.
 * Never logs personal notes or backup contents.
 * Validates schema and data integrity strictly before opening a database write transaction.
 */
class BackupManager(
    private val context: Context,
    private val database: AppDatabase,
    private val preferencesRepository: PreferencesRepository,
    private val onWidgetRefreshRequested: suspend () -> Unit = {}
) {
    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val adapter = moshi.adapter(BackupPayload::class.java).indent("  ")

    suspend fun exportJsonString(includeSettings: Boolean = true): String = withContext(Dispatchers.IO) {
        val dao = database.wordDao()
        val customWords = dao.getAllCustomWords()
        val customExamplesByOwner = dao.getAllCustomExamples().groupBy { it.ownerId }
        val progress = dao.getAllProgress()
        val reviewHistory = dao.getAllReviewHistory()
        val dailyAssignments = dao.getAllAssignments()
        val prefs = preferencesRepository.getPreferences()

        val payload = BackupPayload(
            exportedAtUtcMillis = System.currentTimeMillis(),
            customWords = customWords.map { cw ->
                BackupCustomWord(
                    id = cw.id,
                    word = cw.word,
                    meaningFa = cw.meaningFa,
                    phonetic = cw.phonetic,
                    posFa = cw.posFa,
                    category = cw.category,
                    level = cw.level,
                    createdAtUtcMillis = cw.createdAtUtcMillis,
                    examples = customExamplesByOwner[cw.id].orEmpty()
                        .sortedBy { it.sortOrder }
                        .map { BackupExample(it.en, it.fa) }
                )
            },
            progress = progress.map { p ->
                BackupProgress(
                    wordId = p.wordId,
                    isCustom = p.isCustom,
                    state = p.state,
                    srsStage = p.srsStage,
                    nextReviewEpochDay = p.nextReviewEpochDay,
                    learnedAtUtcMillis = p.learnedAtUtcMillis,
                    lastReviewedUtcMillis = p.lastReviewedUtcMillis,
                    lastRemindedUtcMillis = p.lastRemindedUtcMillis,
                    totalCorrect = p.totalCorrect,
                    totalWrong = p.totalWrong,
                    preSuspendState = p.preSuspendState,
                    preSuspendStage = p.preSuspendStage,
                    preSuspendNextReviewEpochDay = p.preSuspendNextReviewEpochDay
                )
            },
            dailyAssignments = dailyAssignments.map { a ->
                BackupDailyAssignment(
                    tehranEpochDay = a.tehranEpochDay,
                    wordId = a.wordId,
                    isCustom = a.isCustom,
                    assignedAtUtcMillis = a.assignedAtUtcMillis
                )
            },
            reviewHistory = reviewHistory.map { h ->
                BackupReviewHistory(
                    wordId = h.wordId,
                    isCustom = h.isCustom,
                    tehranEpochDay = h.tehranEpochDay,
                    reviewedAtUtcMillis = h.reviewedAtUtcMillis,
                    reviewMode = h.reviewMode,
                    isCorrect = h.isCorrect,
                    previousStage = h.previousStage,
                    newStage = h.newStage
                )
            },
            favorites = dao.getAllFavorites().map { f ->
                BackupFavorite(f.wordId, f.isCustom, f.addedAtUtcMillis)
            },
            notes = dao.getAllNotes().map { n ->
                BackupNote(n.wordId, n.isCustom, n.noteText, n.updatedAtUtcMillis)
            },
            settings = if (includeSettings) prefs.toBackupSettings() else null
        )
        adapter.toJson(payload)
    }

    suspend fun exportToUri(uri: Uri, includeSettings: Boolean = true): BackupResult = withContext(Dispatchers.IO) {
        return@withContext try {
            val json = exportJsonString(includeSettings)
            val stream = context.contentResolver.openOutputStream(uri)
                ?: return@withContext BackupResult.Failure("امکان نوشتن در فایل انتخاب‌شده وجود ندارد.")
            stream.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
            val count = database.wordDao().getAllCustomWords().size + database.wordDao().getAllProgress().size
            BackupResult.ExportSuccess(count)
        } catch (_: Exception) {
            BackupResult.Failure("ذخیره نسخه پشتیبان با خطا مواجه شد. فضای حافظه را بررسی کنید.")
        }
    }

    fun validateJson(rawJson: String): Pair<BackupPayload?, String?> {
        if (rawJson.isBlank()) return null to "فایل پشتیبان خالی است."
        val payload = try {
            adapter.fromJson(rawJson)
        } catch (_: Exception) {
            return null to "ساختار فایل JSON نامعتبر است."
        } ?: return null to "خواندن اطلاعات فایل پشتیبان ناموفق بود."

        if (payload.appId != BackupPayload.BACKUP_APP_ID) {
            return null to "این فایل متعلق به برنامه روزواژه نیست."
        }
        if (payload.schemaVersion > BackupPayload.CURRENT_SCHEMA_VERSION || payload.schemaVersion < 1) {
            return null to "نسخه این فایل پشتیبان با نسخه فعلی برنامه سازگار نیست."
        }
        val validStates = LearningState.entries.map { it.dbValue }.toSet()
        if (payload.progress.any { it.wordId.isBlank() || it.state !in validStates }) {
            return null to "وضعیت یادگیری برخی واژه‌ها در فایل پشتیبان نامعتبر است."
        }
        if (payload.customWords.any { it.id.isBlank() || it.word.isBlank() || it.meaningFa.isBlank() }) {
            return null to "برخی واژه‌های شخصی در فایل پشتیبان ناقص هستند."
        }
        val duplicateCustomKeys = payload.customWords
            .map { PersianSearchNormalizer.normalizeEnglishSpelling(it.word) }
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
        if (duplicateCustomKeys.isNotEmpty()) {
            return null to "در فایل پشتیبان واژه شخصی تکراری وجود دارد."
        }
        return payload to null
    }

    suspend fun importJsonString(
        rawJson: String,
        mode: BackupRestoreMode,
        restoreSettings: Boolean = true
    ): BackupResult = withContext(Dispatchers.IO) {
        val (payload, error) = validateJson(rawJson)
        if (payload == null) {
            return@withContext BackupResult.Failure(error ?: "فایل پشتیبان نامعتبر است.")
        }

        val dao = database.wordDao()
        return@withContext try {
            database.withTransaction {
                if (mode == BackupRestoreMode.REPLACE) {
                    // Never delete bundled_words! Only replace user-owned records.
                    dao.clearCustomExamples()
                    dao.clearCustomWords()
                    dao.clearAllProgress()
                    dao.clearAllAssignments()
                    dao.clearReminderRecords()
                    dao.clearReviewHistory()
                    dao.clearFavorites()
                    dao.clearNotes()
                }

                // Restore custom words & examples (avoid conflicting with bundled words)
                val bundledKeys = dao.getAllBundledWords().map { it.wordKey }.toSet()
                val existingCustomByKey = dao.getAllCustomWords().associateBy { it.wordKey }
                val customIdMap = mutableMapOf<String, String>()
                val customEntities = mutableListOf<CustomWordEntity>()
                val exampleEntities = mutableListOf<ExampleEntity>()

                for (cw in payload.customWords) {
                    val key = PersianSearchNormalizer.normalizeEnglishSpelling(cw.word)
                    if (key in bundledKeys) continue
                    val targetId = if (mode == BackupRestoreMode.MERGE && existingCustomByKey.containsKey(key)) {
                        existingCustomByKey.getValue(key).id
                    } else {
                        cw.id
                    }
                    customIdMap[cw.id] = targetId
                    customEntities.add(
                        CustomWordEntity(
                            id = targetId,
                            word = cw.word.trim(),
                            wordKey = key,
                            meaningFa = cw.meaningFa.trim(),
                            meaningNormalized = PersianSearchNormalizer.normalize(cw.meaningFa),
                            phonetic = cw.phonetic.trim(),
                            posFa = cw.posFa.trim(),
                            category = VocabCategory.fromCode(cw.category).code,
                            level = CefrLevel.fromCode(cw.level).code,
                            createdAtUtcMillis = cw.createdAtUtcMillis
                        )
                    )
                    if (mode == BackupRestoreMode.REPLACE || !existingCustomByKey.containsKey(key)) {
                        cw.examples.forEachIndexed { idx, ex ->
                            if (ex.en.isNotBlank() || ex.fa.isNotBlank()) {
                                exampleEntities.add(
                                    ExampleEntity(
                                        ownerId = targetId,
                                        isCustom = true,
                                        sortOrder = idx,
                                        en = ex.en.trim(),
                                        fa = ex.fa.trim()
                                    )
                                )
                            }
                        }
                    }
                }
                if (customEntities.isNotEmpty()) {
                    dao.upsertCustomWords(customEntities)
                }
                if (exampleEntities.isNotEmpty()) {
                    for (ownerId in exampleEntities.map { it.ownerId }.distinct()) {
                        dao.deleteExamplesForWord(ownerId)
                    }
                    dao.insertExamples(exampleEntities)
                }

                // Restore learning progress
                val progressList = payload.progress.map { p ->
                    val mappedId = if (p.isCustom) customIdMap[p.wordId] ?: p.wordId else p.wordId
                    LearningProgressEntity(
                        wordId = mappedId,
                        isCustom = p.isCustom,
                        state = p.state,
                        srsStage = p.srsStage.coerceIn(0, 5),
                        nextReviewEpochDay = p.nextReviewEpochDay,
                        learnedAtUtcMillis = p.learnedAtUtcMillis,
                        lastReviewedUtcMillis = p.lastReviewedUtcMillis,
                        lastRemindedUtcMillis = p.lastRemindedUtcMillis,
                        totalCorrect = p.totalCorrect.coerceAtLeast(0),
                        totalWrong = p.totalWrong.coerceAtLeast(0),
                        preSuspendState = p.preSuspendState,
                        preSuspendStage = p.preSuspendStage,
                        preSuspendNextReviewEpochDay = p.preSuspendNextReviewEpochDay,
                        lastUndoSnapshot = null
                    )
                }
                if (progressList.isNotEmpty()) {
                    dao.upsertProgressList(progressList)
                }

                // Restore assignments
                if (payload.dailyAssignments.isNotEmpty()) {
                    dao.insertAssignments(
                        payload.dailyAssignments.map { a ->
                            val mappedId = if (a.isCustom) customIdMap[a.wordId] ?: a.wordId else a.wordId
                            DailyAssignmentEntity(a.tehranEpochDay, mappedId, a.isCustom, a.assignedAtUtcMillis)
                        }
                    )
                }

                // Restore review history
                if (payload.reviewHistory.isNotEmpty()) {
                    dao.insertReviewHistoryList(
                        payload.reviewHistory.map { h ->
                            val mappedId = if (h.isCustom) customIdMap[h.wordId] ?: h.wordId else h.wordId
                            ReviewHistoryEntity(
                                wordId = mappedId,
                                isCustom = h.isCustom,
                                tehranEpochDay = h.tehranEpochDay,
                                reviewedAtUtcMillis = h.reviewedAtUtcMillis,
                                reviewMode = h.reviewMode,
                                isCorrect = h.isCorrect,
                                previousStage = h.previousStage,
                                newStage = h.newStage
                            )
                        }
                    )
                }

                // Restore favorites
                if (payload.favorites.isNotEmpty()) {
                    dao.upsertFavorites(
                        payload.favorites.map { f ->
                            val mappedId = if (f.isCustom) customIdMap[f.wordId] ?: f.wordId else f.wordId
                            FavoriteEntity(mappedId, f.isCustom, f.addedAtUtcMillis)
                        }
                    )
                }

                // Restore notes
                if (payload.notes.isNotEmpty()) {
                    dao.upsertNotes(
                        payload.notes.map { n ->
                            val mappedId = if (n.isCustom) customIdMap[n.wordId] ?: n.wordId else n.wordId
                            PersonalNoteEntity(mappedId, n.isCustom, n.noteText, n.updatedAtUtcMillis)
                        }
                    )
                }
            }

            if (restoreSettings && payload.settings != null) {
                preferencesRepository.restoreFromBackup(payload.settings.toUserPreferences())
            }

            runCatching { onWidgetRefreshRequested() }
            BackupResult.ImportSuccess(
                customWordsRestored = payload.customWords.size,
                progressRestored = payload.progress.size,
                notesRestored = payload.notes.size
            )
        } catch (_: Exception) {
            BackupResult.Failure("بازیابی فایل پشتیبان ناموفق بود و اطلاعات قبلی دست‌نخورده باقی ماند.")
        }
    }

    suspend fun importFromUri(
        uri: Uri,
        mode: BackupRestoreMode,
        restoreSettings: Boolean = true
    ): BackupResult = withContext(Dispatchers.IO) {
        return@withContext try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext BackupResult.Failure("امکان خواندن فایل انتخاب‌شده وجود ندارد.")
            val raw = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            importJsonString(raw, mode, restoreSettings)
        } catch (_: Exception) {
            BackupResult.Failure("خواندن فایل پشتیبان با خطا مواجه شد.")
        }
    }

    private fun UserPreferences.toBackupSettings() = BackupSettings(
        startingLevel = startingLevel.code,
        themeMode = themeMode.name,
        colorTheme = colorTheme.name,
        dynamicColorEnabled = dynamicColorEnabled,
        globalTextScale = globalTextScale,
        vocabTextScale = vocabTextScale,
        exampleTextScale = exampleTextScale,
        dailyNewWords = dailyNewWords,
        activeStartMinutes = activeStartMinutes,
        activeEndMinutes = activeEndMinutes,
        remindersPerDay = remindersPerDay,
        remindersEnabled = remindersEnabled,
        reminderSoundEnabled = reminderSoundEnabled,
        reminderVibrationEnabled = reminderVibrationEnabled,
        reviewsDueNotificationEnabled = reviewsDueNotificationEnabled,
        ttsAccent = ttsAccent.name,
        ttsSpeed = ttsSpeed.name,
        enabledReviewModes = enabledReviewModes.map { it.name }
    )

    private fun BackupSettings.toUserPreferences() = UserPreferences(
        startingLevel = CefrLevel.fromCode(startingLevel),
        themeMode = runCatching { ThemeMode.valueOf(themeMode) }.getOrDefault(ThemeMode.SYSTEM),
        colorTheme = runCatching { AppColorTheme.valueOf(colorTheme) }.getOrDefault(AppColorTheme.BLUE),
        dynamicColorEnabled = dynamicColorEnabled,
        globalTextScale = globalTextScale.coerceIn(0.8f, 1.5f),
        vocabTextScale = vocabTextScale.coerceIn(0.8f, 1.5f),
        exampleTextScale = exampleTextScale.coerceIn(0.8f, 1.5f),
        dailyNewWords = dailyNewWords.coerceIn(1, 20),
        activeStartMinutes = activeStartMinutes.coerceIn(0, 23 * 60),
        activeEndMinutes = activeEndMinutes.coerceIn(60, 23 * 60 + 59),
        remindersPerDay = remindersPerDay.coerceIn(1, 12),
        remindersEnabled = remindersEnabled,
        reminderSoundEnabled = reminderSoundEnabled,
        reminderVibrationEnabled = reminderVibrationEnabled,
        reviewsDueNotificationEnabled = reviewsDueNotificationEnabled,
        ttsAccent = runCatching { TtsAccent.valueOf(ttsAccent) }.getOrDefault(TtsAccent.US),
        ttsSpeed = runCatching { TtsSpeed.valueOf(ttsSpeed) }.getOrDefault(TtsSpeed.NORMAL),
        enabledReviewModes = enabledReviewModes
            .mapNotNull { runCatching { ReviewMode.valueOf(it) }.getOrNull() }
            .toSet()
            .takeIf { it.isNotEmpty() }
            ?: ReviewMode.entries.toSet()
    )
}
