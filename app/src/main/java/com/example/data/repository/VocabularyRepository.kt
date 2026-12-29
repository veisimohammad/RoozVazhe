package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.db.AppDatabase
import com.example.data.db.BundledWordEntity
import com.example.data.db.CustomWordEntity
import com.example.data.db.DailyAssignmentEntity
import com.example.data.db.ExampleEntity
import com.example.data.db.FavoriteEntity
import com.example.data.db.LearningProgressEntity
import com.example.data.db.PersonalNoteEntity
import com.example.data.db.ReviewHistoryEntity
import com.example.data.db.WordDao
import com.example.data.model.CefrLevel
import com.example.data.model.ExamplePair
import com.example.data.model.JsonVocabEntryDto
import com.example.data.model.ReviewMode
import com.example.data.model.VocabCategory
import com.example.data.model.VocabDatasetConfig
import com.example.data.model.VocabItem
import com.example.data.preferences.PreferencesRepository
import com.example.domain.LearningState
import com.example.domain.LearningStateMachine
import com.example.domain.LearningStateRecord
import com.example.domain.PersianSearchNormalizer
import com.example.domain.TehranJalaliCalendar
import com.example.domain.UndoSnapshot
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.util.UUID

sealed class RepoResult<out T> {
    data class Success<T>(val data: T) : RepoResult<T>()
    data class Error(val messageFa: String) : RepoResult<Nothing>()
}

data class DailyPlanSummary(
    val tehranEpochDay: Long,
    val assignedTodayCount: Int,
    val newlyAssignedThisCheck: Int,
    val pendingCount: Int,
    val dueReviewCount: Int,
    val allBundledStarted: Boolean
)

data class VocabularyStatsSnapshot(
    val totalWords: Int = 0,
    val newCount: Int = 0,
    val pendingCount: Int = 0,
    val learnedCount: Int = 0,
    val masteredCount: Int = 0,
    val suspendedCount: Int = 0,
    val dueReviewCount: Int = 0,
    val customWordCount: Int = 0,
    val favoriteCount: Int = 0,
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val totalCorrectReviews: Int = 0,
    val totalWrongReviews: Int = 0,
    val weeklyActivity: List<DailyActivityPoint> = emptyList(),
    val monthlyActivity: List<DailyActivityPoint> = emptyList(),
    val levelBreakdown: List<LevelProgressPoint> = emptyList(),
    val hardestWords: List<VocabItem> = emptyList()
) {
    val accuracyPercent: Int
        get() {
            val total = totalCorrectReviews + totalWrongReviews
            return if (total == 0) 0 else ((totalCorrectReviews * 100f) / total).toInt()
        }
}

data class DailyActivityPoint(
    val tehranEpochDay: Long,
    val labelFa: String,
    val learnedCount: Int,
    val reviewCount: Int
)

data class LevelProgressPoint(
    val level: CefrLevel,
    val total: Int,
    val learnedOrMastered: Int
)

class VocabularyRepository(
    private val context: Context,
    private val database: AppDatabase,
    private val preferencesRepository: PreferencesRepository,
    private val onWidgetRefreshRequested: suspend () -> Unit = {}
) {
    private val dao: WordDao = database.wordDao()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val listAdapter by lazy {
        val type = Types.newParameterizedType(List::class.java, JsonVocabEntryDto::class.java)
        moshi.adapter<List<JsonVocabEntryDto>>(type)
    }

    private val vocabAssetFiles = listOf(
        "vocab/a1.json",
        "vocab/a2.json",
        "vocab/b1.json",
        "vocab/b2_part1.json",
        "vocab/b2_part2.json"
    )

    private val levelOrder = mapOf("A1" to 0, "A2" to 1, "B1" to 2, "B2" to 3)

    /**
     * Reactive unified projection of bundled words, custom words, examples,
     * learning progress, favorites, and personal notes.
     */
    fun observeAllVocabItems(): Flow<List<VocabItem>> {
        val baseWordsFlow = combine(
            dao.observeBundledWords(),
            dao.observeCustomWords(),
            dao.observeAllExamples()
        ) { bundled, custom, examples ->
            Triple(bundled, custom, examples.groupBy { it.ownerId })
        }

        val userMetaFlow = combine(
            dao.observeAllProgress(),
            dao.observeAllFavorites(),
            dao.observeAllNotes()
        ) { progress, favorites, notes ->
            Triple(
                progress.associateBy { it.wordId },
                favorites.map { it.wordId }.toSet(),
                notes.associateBy { it.wordId }
            )
        }

        return combine(baseWordsFlow, userMetaFlow) { (bundled, custom, examplesByOwner), (progressMap, favSet, noteMap) ->
            val bundledItems = bundled.map { entity ->
                val prog = progressMap[entity.id]
                val exList = examplesByOwner[entity.id].orEmpty()
                    .sortedBy { it.sortOrder }
                    .map { ExamplePair(it.en, it.fa) }
                VocabItem(
                    id = entity.id,
                    isCustom = false,
                    word = entity.word,
                    meaningFa = entity.meaningFa,
                    phonetic = entity.phonetic,
                    posFa = entity.posFa,
                    category = entity.category,
                    level = entity.level,
                    examples = exList,
                    state = prog?.state?.let(LearningState::fromDb) ?: LearningState.NEW,
                    srsStage = prog?.srsStage ?: 0,
                    nextReviewEpochDay = prog?.nextReviewEpochDay,
                    learnedAtUtcMillis = prog?.learnedAtUtcMillis,
                    lastReviewedUtcMillis = prog?.lastReviewedUtcMillis,
                    lastRemindedUtcMillis = prog?.lastRemindedUtcMillis,
                    totalCorrect = prog?.totalCorrect ?: 0,
                    totalWrong = prog?.totalWrong ?: 0,
                    hasUndo = !prog?.lastUndoSnapshot.isNullOrBlank(),
                    isFavorite = entity.id in favSet,
                    noteText = noteMap[entity.id]?.noteText.orEmpty(),
                    preSuspendState = prog?.preSuspendState?.let(LearningState::fromDb)
                )
            }

            val customItems = custom.map { entity ->
                val prog = progressMap[entity.id]
                val exList = examplesByOwner[entity.id].orEmpty()
                    .sortedBy { it.sortOrder }
                    .map { ExamplePair(it.en, it.fa) }
                VocabItem(
                    id = entity.id,
                    isCustom = true,
                    word = entity.word,
                    meaningFa = entity.meaningFa,
                    phonetic = entity.phonetic,
                    posFa = entity.posFa,
                    category = entity.category,
                    level = entity.level,
                    examples = exList,
                    state = prog?.state?.let(LearningState::fromDb) ?: LearningState.PENDING,
                    srsStage = prog?.srsStage ?: 0,
                    nextReviewEpochDay = prog?.nextReviewEpochDay,
                    learnedAtUtcMillis = prog?.learnedAtUtcMillis,
                    lastReviewedUtcMillis = prog?.lastReviewedUtcMillis,
                    lastRemindedUtcMillis = prog?.lastRemindedUtcMillis,
                    totalCorrect = prog?.totalCorrect ?: 0,
                    totalWrong = prog?.totalWrong ?: 0,
                    hasUndo = !prog?.lastUndoSnapshot.isNullOrBlank(),
                    isFavorite = entity.id in favSet,
                    noteText = noteMap[entity.id]?.noteText.orEmpty(),
                    preSuspendState = prog?.preSuspendState?.let(LearningState::fromDb)
                )
            }

            (bundledItems + customItems).sortedWith(
                compareBy<VocabItem> { levelOrder[it.level] ?: 9 }.thenBy { it.id }
            )
        }.flowOn(Dispatchers.Default)
    }

    fun observeTodayAssignments(epochDay: Long = TehranJalaliCalendar.tehranEpochDay()): Flow<List<DailyAssignmentEntity>> =
        dao.observeAllAssignments()

    fun observeReviewHistory(): Flow<List<ReviewHistoryEntity>> = dao.observeAllReviewHistory()

    suspend fun getAllVocabItemsOnce(): List<VocabItem> = withContext(Dispatchers.IO) {
        val bundled = dao.getAllBundledWords()
        val custom = dao.getAllCustomWords()
        val progressMap = dao.getAllProgress().associateBy { it.wordId }
        val favSet = dao.getAllFavorites().map { it.wordId }.toSet()
        val noteMap = dao.getAllNotes().associateBy { it.wordId }

        val result = ArrayList<VocabItem>(bundled.size + custom.size)
        for (entity in bundled) {
            val prog = progressMap[entity.id]
            val ex = dao.getExamplesForWord(entity.id).map { ExamplePair(it.en, it.fa) }
            result.add(
                VocabItem(
                    id = entity.id,
                    isCustom = false,
                    word = entity.word,
                    meaningFa = entity.meaningFa,
                    phonetic = entity.phonetic,
                    posFa = entity.posFa,
                    category = entity.category,
                    level = entity.level,
                    examples = ex,
                    state = prog?.state?.let(LearningState::fromDb) ?: LearningState.NEW,
                    srsStage = prog?.srsStage ?: 0,
                    nextReviewEpochDay = prog?.nextReviewEpochDay,
                    learnedAtUtcMillis = prog?.learnedAtUtcMillis,
                    lastReviewedUtcMillis = prog?.lastReviewedUtcMillis,
                    lastRemindedUtcMillis = prog?.lastRemindedUtcMillis,
                    totalCorrect = prog?.totalCorrect ?: 0,
                    totalWrong = prog?.totalWrong ?: 0,
                    hasUndo = !prog?.lastUndoSnapshot.isNullOrBlank(),
                    isFavorite = entity.id in favSet,
                    noteText = noteMap[entity.id]?.noteText.orEmpty(),
                    preSuspendState = prog?.preSuspendState?.let(LearningState::fromDb)
                )
            )
        }
        for (entity in custom) {
            val prog = progressMap[entity.id]
            val ex = dao.getExamplesForWord(entity.id).map { ExamplePair(it.en, it.fa) }
            result.add(
                VocabItem(
                    id = entity.id,
                    isCustom = true,
                    word = entity.word,
                    meaningFa = entity.meaningFa,
                    phonetic = entity.phonetic,
                    posFa = entity.posFa,
                    category = entity.category,
                    level = entity.level,
                    examples = ex,
                    state = prog?.state?.let(LearningState::fromDb) ?: LearningState.PENDING,
                    srsStage = prog?.srsStage ?: 0,
                    nextReviewEpochDay = prog?.nextReviewEpochDay,
                    learnedAtUtcMillis = prog?.learnedAtUtcMillis,
                    lastReviewedUtcMillis = prog?.lastReviewedUtcMillis,
                    lastRemindedUtcMillis = prog?.lastRemindedUtcMillis,
                    totalCorrect = prog?.totalCorrect ?: 0,
                    totalWrong = prog?.totalWrong ?: 0,
                    hasUndo = !prog?.lastUndoSnapshot.isNullOrBlank(),
                    isFavorite = entity.id in favSet,
                    noteText = noteMap[entity.id]?.noteText.orEmpty(),
                    preSuspendState = prog?.preSuspendState?.let(LearningState::fromDb)
                )
            )
        }
        result
    }

    suspend fun getVocabItemById(wordId: String): VocabItem? = withContext(Dispatchers.IO) {
        val prog = dao.getProgress(wordId)
        val fav = dao.getAllFavorites().any { it.wordId == wordId }
        val note = dao.getAllNotes().firstOrNull { it.wordId == wordId }?.noteText.orEmpty()
        val ex = dao.getExamplesForWord(wordId).map { ExamplePair(it.en, it.fa) }

        dao.getBundledWordById(wordId)?.let { entity ->
            return@withContext VocabItem(
                id = entity.id,
                isCustom = false,
                word = entity.word,
                meaningFa = entity.meaningFa,
                phonetic = entity.phonetic,
                posFa = entity.posFa,
                category = entity.category,
                level = entity.level,
                examples = ex,
                state = prog?.state?.let(LearningState::fromDb) ?: LearningState.NEW,
                srsStage = prog?.srsStage ?: 0,
                nextReviewEpochDay = prog?.nextReviewEpochDay,
                learnedAtUtcMillis = prog?.learnedAtUtcMillis,
                lastReviewedUtcMillis = prog?.lastReviewedUtcMillis,
                lastRemindedUtcMillis = prog?.lastRemindedUtcMillis,
                totalCorrect = prog?.totalCorrect ?: 0,
                totalWrong = prog?.totalWrong ?: 0,
                hasUndo = !prog?.lastUndoSnapshot.isNullOrBlank(),
                isFavorite = fav,
                noteText = note,
                preSuspendState = prog?.preSuspendState?.let(LearningState::fromDb)
            )
        }
        dao.getCustomWordById(wordId)?.let { entity ->
            return@withContext VocabItem(
                id = entity.id,
                isCustom = true,
                word = entity.word,
                meaningFa = entity.meaningFa,
                phonetic = entity.phonetic,
                posFa = entity.posFa,
                category = entity.category,
                level = entity.level,
                examples = ex,
                state = prog?.state?.let(LearningState::fromDb) ?: LearningState.PENDING,
                srsStage = prog?.srsStage ?: 0,
                nextReviewEpochDay = prog?.nextReviewEpochDay,
                learnedAtUtcMillis = prog?.learnedAtUtcMillis,
                lastReviewedUtcMillis = prog?.lastReviewedUtcMillis,
                lastRemindedUtcMillis = prog?.lastRemindedUtcMillis,
                totalCorrect = prog?.totalCorrect ?: 0,
                totalWrong = prog?.totalWrong ?: 0,
                hasUndo = !prog?.lastUndoSnapshot.isNullOrBlank(),
                isFavorite = fav,
                noteText = note,
                preSuspendState = prog?.preSuspendState?.let(LearningState::fromDb)
            )
        }
        null
    }

    /**
     * Safe Upsert seeding of bundled JSON datasets.
     * Never deletes user progress, custom words, notes, favorites, or review history.
     * Also remaps any migrated `legacy_<wordKey>` progress records to stable dataset IDs.
     */
    suspend fun ensureBundledWordsSeeded(): Int = withContext(Dispatchers.IO) {
        val prefs = preferencesRepository.getPreferences()
        val existingCount = dao.getBundledWordCount()
        if (existingCount >= 500 && prefs.installedDatasetVersion >= VocabDatasetConfig.CURRENT_DATASET_VERSION) {
            return@withContext existingCount
        }

        val bundledEntities = mutableListOf<BundledWordEntity>()
        val exampleEntities = mutableListOf<ExampleEntity>()
        val seenKeys = mutableSetOf<String>()

        for (assetPath in vocabAssetFiles) {
            val raw = context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }
            val entries = listAdapter.fromJson(raw).orEmpty()
            for (dto in entries) {
                val wordKey = PersianSearchNormalizer.normalizeEnglishSpelling(dto.word)
                if (wordKey.isBlank() || !seenKeys.add(wordKey)) continue
                bundledEntities.add(
                    BundledWordEntity(
                        id = dto.id.trim(),
                        word = dto.word.trim(),
                        wordKey = wordKey,
                        meaningFa = dto.meaningFa.trim(),
                        meaningNormalized = PersianSearchNormalizer.normalize(dto.meaningFa),
                        phonetic = dto.phonetic.trim(),
                        posFa = dto.posFa.trim(),
                        category = VocabCategory.fromCode(dto.category).code,
                        level = CefrLevel.fromCode(dto.level).code,
                        datasetVersion = VocabDatasetConfig.CURRENT_DATASET_VERSION
                    )
                )
                dto.examples.forEachIndexed { idx, ex ->
                    if (ex.en.isNotBlank() || ex.fa.isNotBlank()) {
                        exampleEntities.add(
                            ExampleEntity(
                                ownerId = dto.id.trim(),
                                isCustom = false,
                                sortOrder = idx,
                                en = ex.en.trim(),
                                fa = ex.fa.trim()
                            )
                        )
                    }
                }
            }
        }

        database.withTransaction {
            dao.upsertBundledWords(bundledEntities)
            // Refresh examples for bundled IDs only; custom examples remain untouched
            val bundledIds = bundledEntities.map { it.id }
            for (id in bundledIds) {
                dao.deleteExamplesForWord(id)
            }
            dao.insertExamples(exampleEntities)

            // Remap any v1->v2 migrated `legacy_<wordKey>` progress rows to stable bundled IDs
            val idByKey = bundledEntities.associate { it.wordKey to it.id }
            val allProgress = dao.getAllProgress()
            for (prog in allProgress) {
                if (prog.wordId.startsWith("legacy_")) {
                    val key = prog.wordId.removePrefix("legacy_")
                    val targetId = idByKey[key]
                    if (targetId != null) {
                        val existingTarget = dao.getProgress(targetId)
                        if (existingTarget == null) {
                            dao.upsertProgress(prog.copy(wordId = targetId, isCustom = false))
                        }
                        dao.deleteProgressByWordId(prog.wordId)
                    }
                }
            }
        }

        preferencesRepository.setInstalledDatasetVersion(VocabDatasetConfig.CURRENT_DATASET_VERSION)
        bundledEntities.size
    }

    /**
     * Daily assignment rollover anchored strictly to Asia/Tehran learning day.
     * Runs once per Tehran epoch day (never re-assigns twice on the same day).
     * Exact formula: newWordsToday = min(dailyTarget, max(0, 15 - activePendingCount))
     * SUSPENDED and MASTERED words are excluded from activePendingCount.
     */
    suspend fun ensureDailyPlanForToday(
        dailyTarget: Int,
        startingLevel: CefrLevel,
        nowUtcMillis: Long = System.currentTimeMillis()
    ): DailyPlanSummary = withContext(Dispatchers.IO) {
        val todayDay = TehranJalaliCalendar.tehranEpochDay(nowUtcMillis)
        var newlyAssigned = 0
        var assignedToday = 0
        var pendingCount = 0
        var dueCount = 0
        var allStarted = false

        database.withTransaction {
            val existingToday = dao.getAssignmentsForDay(todayDay)
            pendingCount = dao.getPendingCount()

            if (existingToday.isEmpty()) {
                val needed = LearningStateMachine.computeNewWordsToAssign(dailyTarget, pendingCount)
                val bundled = dao.getAllBundledWords()
                val progressMap = dao.getAllProgress().associateBy { it.wordId }
                val startRank = levelOrder[startingLevel.code] ?: 0

                val unassigned = bundled.filter { entity ->
                    val state = progressMap[entity.id]?.state?.let(LearningState::fromDb) ?: LearningState.NEW
                    state == LearningState.NEW
                }

                // Order from startingLevel upwards, then wrap to earlier levels so no words are wasted
                val orderedPool = unassigned.sortedWith(
                    compareBy<BundledWordEntity> {
                        val r = levelOrder[it.level] ?: 0
                        if (r >= startRank) r - startRank else (4 + r)
                    }.thenBy { it.id }
                )

                val chosen = orderedPool.take(needed)
                if (chosen.isNotEmpty()) {
                    val assignments = chosen.map {
                        DailyAssignmentEntity(
                            tehranEpochDay = todayDay,
                            wordId = it.id,
                            isCustom = false,
                            assignedAtUtcMillis = nowUtcMillis
                        )
                    }
                    dao.insertAssignments(assignments)

                    for (word in chosen) {
                        val current = progressMap[word.id].toRecord(word.id)
                        val outcome = LearningStateMachine.assignToPending(current)
                        dao.upsertProgress(outcome.updated.toEntity(isCustom = false, outcome.undoSnapshot))
                    }
                    newlyAssigned = chosen.size
                    pendingCount += chosen.size
                }
                assignedToday = chosen.size
                allStarted = unassigned.isEmpty() || (unassigned.size == chosen.size)
            } else {
                assignedToday = existingToday.size
                val bundled = dao.getAllBundledWords()
                val progressMap = dao.getAllProgress().associateBy { it.wordId }
                allStarted = bundled.all {
                    val st = progressMap[it.id]?.state?.let(LearningState::fromDb) ?: LearningState.NEW
                    st != LearningState.NEW
                }
            }

            dueCount = dao.getDueReviewCount(todayDay)
        }

        if (newlyAssigned > 0) {
            safeRefreshWidget()
        }

        DailyPlanSummary(
            tehranEpochDay = todayDay,
            assignedTodayCount = assignedToday,
            newlyAssignedThisCheck = newlyAssigned,
            pendingCount = pendingCount,
            dueReviewCount = dueCount,
            allBundledStarted = allStarted
        )
    }

    suspend fun markLearned(wordId: String, nowUtcMillis: Long = System.currentTimeMillis()): RepoResult<Unit> =
        withContext(Dispatchers.IO) {
            val isCustom = resolveIsCustom(wordId) ?: return@withContext RepoResult.Error("واژه یافت نشد.")
            val todayDay = TehranJalaliCalendar.tehranEpochDay(nowUtcMillis)
            database.withTransaction {
                val current = dao.getProgress(wordId).toRecord(wordId)
                val outcome = LearningStateMachine.markLearned(current, nowUtcMillis, todayDay)
                dao.upsertProgress(outcome.updated.toEntity(isCustom, outcome.undoSnapshot))
                dao.deletePendingSnoozeForWord(wordId)
            }
            safeRefreshWidget()
            RepoResult.Success(Unit)
        }

    suspend fun markAlreadyKnown(wordId: String, nowUtcMillis: Long = System.currentTimeMillis()): RepoResult<Unit> =
        withContext(Dispatchers.IO) {
            val isCustom = resolveIsCustom(wordId) ?: return@withContext RepoResult.Error("واژه یافت نشد.")
            database.withTransaction {
                val current = dao.getProgress(wordId).toRecord(wordId)
                val outcome = LearningStateMachine.markAlreadyKnown(current, nowUtcMillis)
                dao.upsertProgress(outcome.updated.toEntity(isCustom, outcome.undoSnapshot))
                dao.deletePendingSnoozeForWord(wordId)
            }
            safeRefreshWidget()
            RepoResult.Success(Unit)
        }

    suspend fun suspendWord(wordId: String): RepoResult<Unit> = withContext(Dispatchers.IO) {
        val isCustom = resolveIsCustom(wordId) ?: return@withContext RepoResult.Error("واژه یافت نشد.")
        database.withTransaction {
            val current = dao.getProgress(wordId).toRecord(wordId)
            val outcome = LearningStateMachine.suspendWord(current)
            dao.upsertProgress(outcome.updated.toEntity(isCustom, outcome.undoSnapshot))
            dao.deletePendingSnoozeForWord(wordId)
        }
        safeRefreshWidget()
        RepoResult.Success(Unit)
    }

    suspend fun resumeWord(wordId: String): RepoResult<Unit> = withContext(Dispatchers.IO) {
        val isCustom = resolveIsCustom(wordId) ?: return@withContext RepoResult.Error("واژه یافت نشد.")
        database.withTransaction {
            val current = dao.getProgress(wordId).toRecord(wordId)
            val outcome = LearningStateMachine.resumeWord(current)
            dao.upsertProgress(outcome.updated.toEntity(isCustom, outcome.undoSnapshot))
        }
        safeRefreshWidget()
        RepoResult.Success(Unit)
    }

    suspend fun undoLastTransition(wordId: String): RepoResult<LearningState> = withContext(Dispatchers.IO) {
        val existing = dao.getProgress(wordId)
            ?: return@withContext RepoResult.Error("تغییری برای واگردانی وجود ندارد.")
        val snapshot = UndoSnapshot.decode(existing.lastUndoSnapshot)
            ?: return@withContext RepoResult.Error("تغییری برای واگردانی وجود ندارد.")
        val restored = LearningStateMachine.applyUndo(existing.toRecord(wordId), snapshot)
        database.withTransaction {
            dao.upsertProgress(restored.toEntity(existing.isCustom, undoSnapshot = null))
        }
        safeRefreshWidget()
        RepoResult.Success(restored.state)
    }

    suspend fun recordReviewAnswer(
        wordId: String,
        isCorrect: Boolean,
        mode: ReviewMode,
        nowUtcMillis: Long = System.currentTimeMillis()
    ): RepoResult<LearningState> = withContext(Dispatchers.IO) {
        val isCustom = resolveIsCustom(wordId) ?: return@withContext RepoResult.Error("واژه یافت نشد.")
        val todayDay = TehranJalaliCalendar.tehranEpochDay(nowUtcMillis)
        var newState = LearningState.PENDING
        database.withTransaction {
            val current = dao.getProgress(wordId).toRecord(wordId)
            val outcome = LearningStateMachine.recordReviewAnswer(
                record = current,
                isCorrect = isCorrect,
                nowUtcMillis = nowUtcMillis,
                todayTehranEpochDay = todayDay
            )
            dao.upsertProgress(outcome.updated.toEntity(isCustom, outcome.undoSnapshot))
            dao.insertReviewHistory(
                ReviewHistoryEntity(
                    wordId = wordId,
                    isCustom = isCustom,
                    tehranEpochDay = todayDay,
                    reviewedAtUtcMillis = nowUtcMillis,
                    reviewMode = mode.code,
                    isCorrect = isCorrect,
                    previousStage = current.srsStage,
                    newStage = outcome.updated.srsStage
                )
            )
            newState = outcome.updated.state
        }
        safeRefreshWidget()
        RepoResult.Success(newState)
    }

    suspend fun markWordReminded(wordId: String, utcMillis: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            val existing = dao.getProgress(wordId) ?: return@withContext
            dao.upsertProgress(existing.copy(lastRemindedUtcMillis = utcMillis))
        }

    /**
     * Clarified rule: Only English word and Persian meaning are required.
     * Phonetic, POS, category, level, and examples are all optional.
     */
    suspend fun addCustomWord(
        word: String,
        meaningFa: String,
        phonetic: String = "",
        posFa: String = "",
        category: String = VocabCategory.DAILY.code,
        level: String = CefrLevel.A1.code,
        examples: List<ExamplePair> = emptyList(),
        nowUtcMillis: Long = System.currentTimeMillis()
    ): RepoResult<String> = withContext(Dispatchers.IO) {
        val cleanWord = word.trim()
        val cleanMeaning = meaningFa.trim()
        if (cleanWord.isBlank()) return@withContext RepoResult.Error("وارد کردن واژه انگلیسی الزامی است.")
        if (cleanMeaning.isBlank()) return@withContext RepoResult.Error("وارد کردن معنی فارسی الزامی است.")

        val wordKey = PersianSearchNormalizer.normalizeEnglishSpelling(cleanWord)
        if (dao.getBundledWordByKey(wordKey) != null) {
            return@withContext RepoResult.Error("این واژه در مجموعه اصلی برنامه وجود دارد.")
        }
        if (dao.getCustomWordByKey(wordKey) != null) {
            return@withContext RepoResult.Error("این واژه قبلاً به فهرست شخصی اضافه شده است.")
        }

        val id = "custom_${UUID.randomUUID()}"
        val customEntity = CustomWordEntity(
            id = id,
            word = cleanWord,
            wordKey = wordKey,
            meaningFa = cleanMeaning,
            meaningNormalized = PersianSearchNormalizer.normalize(cleanMeaning),
            phonetic = phonetic.trim(),
            posFa = posFa.trim(),
            category = if (category.isBlank()) VocabCategory.DAILY.code else VocabCategory.fromCode(category).code,
            level = if (level.isBlank()) CefrLevel.A1.code else CefrLevel.fromCode(level).code,
            createdAtUtcMillis = nowUtcMillis
        )
        val exampleEntities = examples
            .filter { it.en.isNotBlank() || it.fa.isNotBlank() }
            .mapIndexed { idx, ex ->
                ExampleEntity(
                    ownerId = id,
                    isCustom = true,
                    sortOrder = idx,
                    en = ex.en.trim(),
                    fa = ex.fa.trim()
                )
            }

        database.withTransaction {
            dao.upsertCustomWord(customEntity)
            if (exampleEntities.isNotEmpty()) {
                dao.insertExamples(exampleEntities)
            }
            dao.upsertProgress(
                LearningProgressEntity(
                    wordId = id,
                    isCustom = true,
                    state = LearningState.PENDING.dbValue
                )
            )
            dao.insertAssignments(
                listOf(
                    DailyAssignmentEntity(
                        tehranEpochDay = TehranJalaliCalendar.tehranEpochDay(nowUtcMillis),
                        wordId = id,
                        isCustom = true,
                        assignedAtUtcMillis = nowUtcMillis
                    )
                )
            )
        }
        safeRefreshWidget()
        RepoResult.Success(id)
    }

    /**
     * Only custom words may be edited. Bundled words are strictly immutable.
     */
    suspend fun updateCustomWord(
        wordId: String,
        word: String,
        meaningFa: String,
        phonetic: String = "",
        posFa: String = "",
        category: String = VocabCategory.DAILY.code,
        level: String = CefrLevel.A1.code,
        examples: List<ExamplePair> = emptyList()
    ): RepoResult<Unit> = withContext(Dispatchers.IO) {
        val existing = dao.getCustomWordById(wordId)
            ?: return@withContext RepoResult.Error("تنها واژه‌های شخصی قابل ویرایش هستند.")

        val cleanWord = word.trim()
        val cleanMeaning = meaningFa.trim()
        if (cleanWord.isBlank()) return@withContext RepoResult.Error("وارد کردن واژه انگلیسی الزامی است.")
        if (cleanMeaning.isBlank()) return@withContext RepoResult.Error("وارد کردن معنی فارسی الزامی است.")

        val wordKey = PersianSearchNormalizer.normalizeEnglishSpelling(cleanWord)
        val duplicateBundled = dao.getBundledWordByKey(wordKey)
        if (duplicateBundled != null) {
            return@withContext RepoResult.Error("این واژه در مجموعه اصلی برنامه وجود دارد.")
        }
        val duplicateCustom = dao.getCustomWordByKey(wordKey)
        if (duplicateCustom != null && duplicateCustom.id != wordId) {
            return@withContext RepoResult.Error("واژه دیگری با همین نام در فهرست شخصی وجود دارد.")
        }

        val updated = existing.copy(
            word = cleanWord,
            wordKey = wordKey,
            meaningFa = cleanMeaning,
            meaningNormalized = PersianSearchNormalizer.normalize(cleanMeaning),
            phonetic = phonetic.trim(),
            posFa = posFa.trim(),
            category = if (category.isBlank()) VocabCategory.DAILY.code else VocabCategory.fromCode(category).code,
            level = if (level.isBlank()) CefrLevel.A1.code else CefrLevel.fromCode(level).code
        )
        val exampleEntities = examples
            .filter { it.en.isNotBlank() || it.fa.isNotBlank() }
            .mapIndexed { idx, ex ->
                ExampleEntity(
                    ownerId = wordId,
                    isCustom = true,
                    sortOrder = idx,
                    en = ex.en.trim(),
                    fa = ex.fa.trim()
                )
            }

        database.withTransaction {
            dao.upsertCustomWord(updated)
            dao.deleteExamplesForWord(wordId)
            if (exampleEntities.isNotEmpty()) {
                dao.insertExamples(exampleEntities)
            }
        }
        safeRefreshWidget()
        RepoResult.Success(Unit)
    }

    /**
     * Only custom words may be deleted. Bundled words cannot be deleted.
     */
    suspend fun deleteCustomWord(wordId: String): RepoResult<Unit> = withContext(Dispatchers.IO) {
        if (dao.getCustomWordById(wordId) == null) {
            return@withContext RepoResult.Error("تنها واژه‌های شخصی قابل حذف هستند.")
        }
        database.withTransaction {
            dao.deleteCustomWordById(wordId)
            dao.deleteExamplesForWord(wordId)
            dao.deleteProgressByWordId(wordId)
            dao.deleteAssignmentsForWord(wordId)
            dao.deletePendingSnoozeForWord(wordId)
            dao.deleteReviewHistoryForWord(wordId)
            dao.deleteNoteForWord(wordId)
            dao.deleteFavorite(wordId)
        }
        safeRefreshWidget()
        RepoResult.Success(Unit)
    }

    suspend fun toggleFavorite(wordId: String, nowUtcMillis: Long = System.currentTimeMillis()): Boolean =
        withContext(Dispatchers.IO) {
            val isCustom = resolveIsCustom(wordId) ?: return@withContext false
            val currentlyFav = dao.getAllFavorites().any { it.wordId == wordId }
            if (currentlyFav) {
                dao.deleteFavorite(wordId)
                false
            } else {
                dao.upsertFavorite(FavoriteEntity(wordId = wordId, isCustom = isCustom, addedAtUtcMillis = nowUtcMillis))
                true
            }
        }

    suspend fun saveNote(wordId: String, noteText: String, nowUtcMillis: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            val isCustom = resolveIsCustom(wordId) ?: return@withContext
            val trimmed = noteText.trim()
            if (trimmed.isEmpty()) {
                dao.deleteNoteForWord(wordId)
            } else {
                dao.upsertNote(
                    PersonalNoteEntity(
                        wordId = wordId,
                        isCustom = isCustom,
                        noteText = trimmed,
                        updatedAtUtcMillis = nowUtcMillis
                    )
                )
            }
        }

    suspend fun resetAllProgress() = withContext(Dispatchers.IO) {
        database.withTransaction {
            dao.clearAllProgress()
            dao.clearAllAssignments()
            dao.clearReminderRecords()
            dao.clearReviewHistory()
            dao.clearFavorites()
            dao.clearNotes()
        }
        safeRefreshWidget()
    }

    fun computeStats(
        items: List<VocabItem>,
        history: List<ReviewHistoryEntity>,
        nowUtcMillis: Long = System.currentTimeMillis()
    ): VocabularyStatsSnapshot {
        val todayDay = TehranJalaliCalendar.tehranEpochDay(nowUtcMillis)
        val newCount = items.count { it.state == LearningState.NEW }
        val pendingCount = items.count { it.state == LearningState.PENDING }
        val learnedCount = items.count { it.state == LearningState.LEARNED }
        val masteredCount = items.count { it.state == LearningState.MASTERED }
        val suspendedCount = items.count { it.state == LearningState.SUSPENDED }
        val dueCount = items.count {
            it.state == LearningState.LEARNED && it.nextReviewEpochDay != null && it.nextReviewEpochDay <= todayDay
        }
        val customCount = items.count { it.isCustom }
        val favCount = items.count { it.isFavorite }

        val activeDays = mutableSetOf<Long>()
        val learnedByDay = mutableMapOf<Long, Int>()
        val reviewsByDay = mutableMapOf<Long, Int>()

        for (item in items) {
            val learnedTs = item.learnedAtUtcMillis ?: continue
            val day = TehranJalaliCalendar.tehranEpochDay(learnedTs)
            activeDays.add(day)
            learnedByDay[day] = (learnedByDay[day] ?: 0) + 1
        }
        for (entry in history) {
            activeDays.add(entry.tehranEpochDay)
            reviewsByDay[entry.tehranEpochDay] = (reviewsByDay[entry.tehranEpochDay] ?: 0) + 1
        }

        val (currentStreak, bestStreak) = calculateStreaks(activeDays, todayDay)

        val weekly = (6 downTo 0).map { offset ->
            val d = todayDay - offset
            val jalali = TehranJalaliCalendar.jalaliFromTehranEpochDay(d)
            DailyActivityPoint(
                tehranEpochDay = d,
                labelFa = jalali.formatFa(includeYear = false),
                learnedCount = learnedByDay[d] ?: 0,
                reviewCount = reviewsByDay[d] ?: 0
            )
        }

        val monthly = (29 downTo 0).map { offset ->
            val d = todayDay - offset
            val jalali = TehranJalaliCalendar.jalaliFromTehranEpochDay(d)
            DailyActivityPoint(
                tehranEpochDay = d,
                labelFa = jalali.formatFa(includeYear = false),
                learnedCount = learnedByDay[d] ?: 0,
                reviewCount = reviewsByDay[d] ?: 0
            )
        }

        val levelBreakdown = CefrLevel.entries.map { lvl ->
            val lvlItems = items.filter { it.level.equals(lvl.code, ignoreCase = true) }
            val completed = lvlItems.count { it.state == LearningState.LEARNED || it.state == LearningState.MASTERED }
            LevelProgressPoint(lvl, lvlItems.size, completed)
        }

        val hardest = items
            .filter { it.totalWrong > 0 }
            .sortedWith(compareByDescending<VocabItem> { it.totalWrong }.thenBy { it.totalCorrect })
            .take(10)

        return VocabularyStatsSnapshot(
            totalWords = items.size,
            newCount = newCount,
            pendingCount = pendingCount,
            learnedCount = learnedCount,
            masteredCount = masteredCount,
            suspendedCount = suspendedCount,
            dueReviewCount = dueCount,
            customWordCount = customCount,
            favoriteCount = favCount,
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            totalCorrectReviews = history.count { it.isCorrect },
            totalWrongReviews = history.count { !it.isCorrect },
            weeklyActivity = weekly,
            monthlyActivity = monthly,
            levelBreakdown = levelBreakdown,
            hardestWords = hardest
        )
    }

    private suspend fun resolveIsCustom(wordId: String): Boolean? {
        if (dao.getBundledWordById(wordId) != null) return false
        if (dao.getCustomWordById(wordId) != null) return true
        return null
    }

    private suspend fun safeRefreshWidget() {
        runCatching { onWidgetRefreshRequested() }
    }

    private fun LearningProgressEntity?.toRecord(wordId: String): LearningStateRecord {
        if (this == null) return LearningStateRecord(wordId = wordId, state = LearningState.NEW)
        return LearningStateRecord(
            wordId = wordId,
            state = LearningState.fromDb(state),
            srsStage = srsStage,
            nextReviewEpochDay = nextReviewEpochDay,
            learnedAtUtcMillis = learnedAtUtcMillis,
            lastReviewedUtcMillis = lastReviewedUtcMillis,
            lastRemindedUtcMillis = lastRemindedUtcMillis,
            totalCorrect = totalCorrect,
            totalWrong = totalWrong,
            preSuspendState = preSuspendState?.let(LearningState::fromDb),
            preSuspendStage = preSuspendStage,
            preSuspendNextReviewEpochDay = preSuspendNextReviewEpochDay
        )
    }

    private fun LearningStateRecord.toEntity(
        isCustom: Boolean,
        undoSnapshot: UndoSnapshot?
    ): LearningProgressEntity = LearningProgressEntity(
        wordId = wordId,
        isCustom = isCustom,
        state = state.dbValue,
        srsStage = srsStage,
        nextReviewEpochDay = nextReviewEpochDay,
        learnedAtUtcMillis = learnedAtUtcMillis,
        lastReviewedUtcMillis = lastReviewedUtcMillis,
        lastRemindedUtcMillis = lastRemindedUtcMillis,
        totalCorrect = totalCorrect,
        totalWrong = totalWrong,
        preSuspendState = preSuspendState?.dbValue,
        preSuspendStage = preSuspendStage,
        preSuspendNextReviewEpochDay = preSuspendNextReviewEpochDay,
        lastUndoSnapshot = undoSnapshot?.encode()
    )

    companion object {
        fun calculateStreaks(activeDays: Set<Long>, todayEpochDay: Long): Pair<Int, Int> {
            if (activeDays.isEmpty()) return 0 to 0
            val sorted = activeDays.sorted()
            var best = 1
            var run = 1
            for (i in 1 until sorted.size) {
                if (sorted[i] == sorted[i - 1] + 1) {
                    run++
                    if (run > best) best = run
                } else if (sorted[i] != sorted[i - 1]) {
                    run = 1
                }
            }
            val startDay = when {
                todayEpochDay in activeDays -> todayEpochDay
                (todayEpochDay - 1) in activeDays -> todayEpochDay - 1
                else -> return 0 to best
            }
            var current = 0
            var cursor = startDay
            while (cursor in activeDays) {
                current++
                cursor--
            }
            return current to maxOf(best, current)
        }
    }
}
