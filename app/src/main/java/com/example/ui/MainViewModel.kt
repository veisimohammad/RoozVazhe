package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.backup.BackupRestoreMode
import com.example.data.backup.BackupResult
import com.example.data.model.AppColorTheme
import com.example.data.model.CefrLevel
import com.example.data.model.ExamplePair
import com.example.data.model.ReviewMode
import com.example.data.model.ThemeMode
import com.example.data.model.TtsAccent
import com.example.data.model.TtsSpeed
import com.example.data.model.UserPreferences
import com.example.data.model.VocabItem
import com.example.data.repository.DailyPlanSummary
import com.example.data.repository.RepoResult
import com.example.data.repository.VocabularyStatsSnapshot
import com.example.domain.LearningState
import com.example.domain.PlacementQuestion
import com.example.domain.PlacementResult
import com.example.domain.PlacementTestEngine
import com.example.domain.PlacementVocabItem
import com.example.domain.TehranJalaliCalendar
import com.example.domain.toFa
import com.example.notifications.ReminderHealthSnapshot
import com.example.tts.TtsState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MainUiState(
    val isReady: Boolean = false,
    val allWords: List<VocabItem> = emptyList(),
    val assignedTodayIds: Set<String> = emptySet(),
    val pendingWords: List<VocabItem> = emptyList(),
    val dueReviewWords: List<VocabItem> = emptyList(),
    val learnedTodayCount: Int = 0,
    val dailyPlanSummary: DailyPlanSummary? = null,
    val stats: VocabularyStatsSnapshot = VocabularyStatsSnapshot(),
    val preferences: UserPreferences = UserPreferences(),
    val ttsState: TtsState = TtsState.Initializing,
    val reminderHealth: ReminderHealthSnapshot? = null,
    val lastUndoWordId: String? = null
)

data class ReviewQuestionItem(
    val target: VocabItem,
    val mode: ReviewMode,
    val options: List<VocabItem>
)

data class PlacementTestUiState(
    val active: Boolean = false,
    val questions: List<PlacementQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val answers: Map<String, Boolean> = emptyMap(),
    val result: PlacementResult? = null
)

class MainViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.vocabularyRepository
    private val prefsRepo = container.preferencesRepository
    private val reminderScheduler = container.reminderScheduler
    private val tts = container.pronunciationManager
    private val backupManager = container.backupManager

    private val _isSeeded = MutableStateFlow(false)
    private val _dailySummary = MutableStateFlow<DailyPlanSummary?>(null)
    private val _reminderHealth = MutableStateFlow<ReminderHealthSnapshot?>(null)
    private val _lastUndoWordId = MutableStateFlow<String?>(null)
    private val _placementState = MutableStateFlow(PlacementTestUiState())
    val placementState: StateFlow<PlacementTestUiState> = _placementState.asStateFlow()

    val uiState: StateFlow<MainUiState> = combine(
        repo.observeAllVocabItems(),
        repo.observeTodayAssignments(),
        repo.observeReviewHistory(),
        prefsRepo.preferencesFlow,
        tts.ttsState
    ) { words, allAssignments, history, prefs, ttsState ->
        val today = TehranJalaliCalendar.tehranEpochDay()
        val assignedTodayIds = allAssignments
            .filter { it.tehranEpochDay == today }
            .map { it.wordId }
            .toSet()
        val pending = words.filter { it.state == LearningState.PENDING }
            .sortedByDescending { it.id in assignedTodayIds }
        val dueReviews = words.filter {
            it.state == LearningState.LEARNED && it.nextReviewEpochDay != null && it.nextReviewEpochDay <= today
        }.sortedBy { it.nextReviewEpochDay }
        val learnedToday = words.count {
            it.learnedAtUtcMillis != null && TehranJalaliCalendar.tehranEpochDay(it.learnedAtUtcMillis) == today
        }
        val stats = repo.computeStats(words, history)

        MainUiState(
            isReady = _isSeeded.value,
            allWords = words,
            assignedTodayIds = assignedTodayIds,
            pendingWords = pending,
            dueReviewWords = dueReviews,
            learnedTodayCount = learnedToday,
            dailyPlanSummary = _dailySummary.value,
            stats = stats,
            preferences = prefs,
            ttsState = ttsState,
            reminderHealth = _reminderHealth.value,
            lastUndoWordId = _lastUndoWordId.value
        )
    }.combine(_isSeeded) { state, ready ->
        state.copy(isReady = ready)
    }.flowOn(Dispatchers.Default).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        initializeAppData()
    }

    private fun initializeAppData() {
        viewModelScope.launch {
            repo.ensureBundledWordsSeeded()
            val prefs = prefsRepo.getPreferences()
            _dailySummary.value = repo.ensureDailyPlanForToday(
                dailyTarget = prefs.dailyNewWords,
                startingLevel = prefs.startingLevel
            )
            _isSeeded.value = true
            tts.checkAccentStatus(prefs.ttsAccent)
            // Never overwrite an active schedule on ordinary restart
            reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = false)
            _reminderHealth.value = reminderScheduler.getReminderHealth()
        }
    }

    fun refreshReminderHealth() {
        viewModelScope.launch {
            _reminderHealth.value = reminderScheduler.getReminderHealth()
        }
    }

    fun speakWord(text: String) {
        val prefs = uiState.value.preferences
        tts.speak(text, prefs.ttsAccent, prefs.ttsSpeed)
    }

    fun stopSpeaking() {
        tts.stop()
    }

    fun openInstallTtsVoice() {
        tts.openInstallVoiceData()
    }

    fun markLearned(wordId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repo.markLearned(wordId)
            if (res is RepoResult.Success) {
                _lastUndoWordId.value = wordId
                reminderScheduler.cancelSnoozeForWord(wordId)
                val prefs = prefsRepo.getPreferences()
                if (container.database.wordDao().getPendingCount() == 0) {
                    reminderScheduler.cancelAllRegularReminders()
                } else {
                    reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = false)
                }
                _reminderHealth.value = reminderScheduler.getReminderHealth()
                onDone()
            }
        }
    }

    fun markAlreadyKnown(wordId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repo.markAlreadyKnown(wordId)
            if (res is RepoResult.Success) {
                _lastUndoWordId.value = wordId
                reminderScheduler.cancelSnoozeForWord(wordId)
                _reminderHealth.value = reminderScheduler.getReminderHealth()
                onDone()
            }
        }
    }

    fun suspendWord(wordId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repo.suspendWord(wordId)
            if (res is RepoResult.Success) {
                _lastUndoWordId.value = wordId
                reminderScheduler.cancelSnoozeForWord(wordId)
                _reminderHealth.value = reminderScheduler.getReminderHealth()
                onDone()
            }
        }
    }

    fun resumeWord(wordId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val res = repo.resumeWord(wordId)
            if (res is RepoResult.Success) {
                _lastUndoWordId.value = wordId
                val prefs = prefsRepo.getPreferences()
                reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = false)
                _reminderHealth.value = reminderScheduler.getReminderHealth()
                onDone()
            }
        }
    }

    fun undoWordTransition(wordId: String, onResult: (String) -> Unit = {}) {
        viewModelScope.launch {
            when (val res = repo.undoLastTransition(wordId)) {
                is RepoResult.Success -> {
                    _lastUndoWordId.value = null
                    val prefs = prefsRepo.getPreferences()
                    reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = false)
                    _reminderHealth.value = reminderScheduler.getReminderHealth()
                    onResult("تغییر واژه با موفقیت واگردانی شد.")
                }
                is RepoResult.Error -> onResult(res.messageFa)
            }
        }
    }

    fun recordReviewAnswer(
        wordId: String,
        isCorrect: Boolean,
        mode: ReviewMode,
        onComplete: (LearningState) -> Unit = {}
    ) {
        viewModelScope.launch {
            when (val res = repo.recordReviewAnswer(wordId, isCorrect, mode)) {
                is RepoResult.Success -> {
                    val prefs = prefsRepo.getPreferences()
                    reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = false)
                    _reminderHealth.value = reminderScheduler.getReminderHealth()
                    onComplete(res.data)
                }
                is RepoResult.Error -> Unit
            }
        }
    }

    /**
     * Generates a varied review session covering all user-enabled review modes.
     * Avoids immediate repetition of the same word in back-to-back sessions where possible.
     */
    fun buildReviewSession(limit: Int = 15, lastWordId: String? = null): List<ReviewQuestionItem> {
        val state = uiState.value
        val enabledModes = state.preferences.enabledReviewModes.ifEmpty { ReviewMode.entries.toSet() }.toList()
        val duePool = state.dueReviewWords
        val fallbackPool = if (duePool.isNotEmpty()) {
            duePool
        } else {
            state.allWords.filter { it.state == LearningState.LEARNED || it.state == LearningState.PENDING }
                .shuffled()
                .take(limit)
        }
        val ordered = fallbackPool.toMutableList().apply {
            shuffle()
            if (size > 1 && lastWordId != null && first().id == lastWordId) {
                val swapIdx = indexOfFirst { it.id != lastWordId }
                if (swapIdx > 0) {
                    val tmp = this[0]
                    this[0] = this[swapIdx]
                    this[swapIdx] = tmp
                }
            }
        }.take(limit)

        val allPool = state.allWords
        return ordered.mapIndexed { idx, target ->
            val mode = enabledModes[idx % enabledModes.size]
            val distractors = allPool
                .filter { it.id != target.id && it.meaningFa != target.meaningFa }
                .shuffled()
                .take(3)
            val options = (distractors + target).shuffled()
            ReviewQuestionItem(target = target, mode = mode, options = options)
        }
    }

    fun addCustomWord(
        word: String,
        meaningFa: String,
        phonetic: String,
        posFa: String,
        category: String,
        level: String,
        examples: List<ExamplePair>,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = repo.addCustomWord(word, meaningFa, phonetic, posFa, category, level, examples)) {
                is RepoResult.Success -> {
                    val prefs = prefsRepo.getPreferences()
                    reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = false)
                    _reminderHealth.value = reminderScheduler.getReminderHealth()
                    onSuccess(res.data)
                }
                is RepoResult.Error -> onError(res.messageFa)
            }
        }
    }

    fun updateCustomWord(
        wordId: String,
        word: String,
        meaningFa: String,
        phonetic: String,
        posFa: String,
        category: String,
        level: String,
        examples: List<ExamplePair>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = repo.updateCustomWord(wordId, word, meaningFa, phonetic, posFa, category, level, examples)) {
                is RepoResult.Success -> onSuccess()
                is RepoResult.Error -> onError(res.messageFa)
            }
        }
    }

    fun deleteCustomWord(wordId: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = repo.deleteCustomWord(wordId)) {
                is RepoResult.Success -> {
                    reminderScheduler.cancelSnoozeForWord(wordId)
                    onSuccess()
                }
                is RepoResult.Error -> onError(res.messageFa)
            }
        }
    }

    fun toggleFavorite(wordId: String) {
        viewModelScope.launch { repo.toggleFavorite(wordId) }
    }

    fun saveNote(wordId: String, noteText: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveNote(wordId, noteText)
            onSaved()
        }
    }

    // --- Onboarding & Placement Test ---
    fun startPlacementTest() {
        val items = uiState.value.allWords
            .filter { !it.isCustom }
            .map { PlacementVocabItem(it.id, it.word, it.meaningFa, it.level) }
        val qs = PlacementTestEngine.buildTest(items)
        _placementState.value = PlacementTestUiState(
            active = true,
            questions = qs,
            currentIndex = 0,
            answers = emptyMap(),
            result = null
        )
    }

    fun answerPlacementQuestion(questionWordId: String, isCorrect: Boolean) {
        val cur = _placementState.value
        val updatedAnswers = cur.answers + (questionWordId to isCorrect)
        val nextIndex = cur.currentIndex + 1
        if (nextIndex >= cur.questions.size) {
            val result = PlacementTestEngine.evaluate(updatedAnswers, cur.questions)
            _placementState.value = cur.copy(
                answers = updatedAnswers,
                currentIndex = cur.questions.lastIndex.coerceAtLeast(0),
                result = result
            )
        } else {
            _placementState.value = cur.copy(
                answers = updatedAnswers,
                currentIndex = nextIndex
            )
        }
    }

    fun dismissPlacementTest() {
        _placementState.value = PlacementTestUiState()
    }

    fun completeOnboarding(
        startingLevel: CefrLevel,
        dailyTarget: Int,
        startMinutes: Int,
        endMinutes: Int,
        accent: TtsAccent,
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            prefsRepo.setStartingLevel(startingLevel)
            prefsRepo.setDailyNewWords(dailyTarget)
            prefsRepo.setActiveHours(startMinutes, endMinutes)
            prefsRepo.setTtsAccent(accent)
            prefsRepo.setOnboardingCompleted(true)
            val prefs = prefsRepo.getPreferences()
            _dailySummary.value = repo.ensureDailyPlanForToday(prefs.dailyNewWords, prefs.startingLevel)
            tts.checkAccentStatus(prefs.ttsAccent)
            reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = true)
            _reminderHealth.value = reminderScheduler.getReminderHealth()
            _placementState.value = PlacementTestUiState()
            onDone()
        }
    }

    // --- Settings ---
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    fun setColorTheme(theme: AppColorTheme) = viewModelScope.launch { prefsRepo.setColorTheme(theme) }
    fun setDynamicColorEnabled(enabled: Boolean) = viewModelScope.launch { prefsRepo.setDynamicColorEnabled(enabled) }
    fun setGlobalTextScale(scale: Float) = viewModelScope.launch { prefsRepo.setGlobalTextScale(scale) }
    fun setVocabTextScale(scale: Float) = viewModelScope.launch { prefsRepo.setVocabTextScale(scale) }
    fun setExampleTextScale(scale: Float) = viewModelScope.launch { prefsRepo.setExampleTextScale(scale) }

    fun setStartingLevel(level: CefrLevel) = viewModelScope.launch {
        prefsRepo.setStartingLevel(level)
    }

    fun setDailyNewWords(count: Int) = viewModelScope.launch {
        prefsRepo.setDailyNewWords(count)
    }

    fun setActiveHours(startMinutes: Int, endMinutes: Int) = viewModelScope.launch {
        prefsRepo.setActiveHours(startMinutes, endMinutes)
        val prefs = prefsRepo.getPreferences()
        reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = true)
        _reminderHealth.value = reminderScheduler.getReminderHealth()
    }

    fun setRemindersPerDay(count: Int) = viewModelScope.launch {
        prefsRepo.setRemindersPerDay(count)
        val prefs = prefsRepo.getPreferences()
        reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = true)
        _reminderHealth.value = reminderScheduler.getReminderHealth()
    }

    fun setRemindersEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setRemindersEnabled(enabled)
        val prefs = prefsRepo.getPreferences()
        reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = true)
        _reminderHealth.value = reminderScheduler.getReminderHealth()
    }

    fun setReminderSound(enabled: Boolean) = viewModelScope.launch { prefsRepo.setReminderSound(enabled) }
    fun setReminderVibration(enabled: Boolean) = viewModelScope.launch { prefsRepo.setReminderVibration(enabled) }

    fun togglePauseToday() = viewModelScope.launch {
        val prefs = prefsRepo.getPreferences()
        val today = TehranJalaliCalendar.tehranEpochDay()
        val newPauseDay = if (prefs.pausedForTehranEpochDay == today) -1L else today
        prefsRepo.setPausedForDay(newPauseDay)
        val updated = prefsRepo.getPreferences()
        reminderScheduler.ensureGlobalSchedule(updated, forceRegenerate = true)
        _reminderHealth.value = reminderScheduler.getReminderHealth()
    }

    fun setReviewsDueNotificationEnabled(enabled: Boolean) = viewModelScope.launch {
        prefsRepo.setReviewsDueNotificationEnabled(enabled)
    }

    fun setTtsAccent(accent: TtsAccent) = viewModelScope.launch {
        prefsRepo.setTtsAccent(accent)
        tts.checkAccentStatus(accent)
    }

    fun setTtsSpeed(speed: TtsSpeed) = viewModelScope.launch {
        prefsRepo.setTtsSpeed(speed)
    }

    fun toggleReviewMode(mode: ReviewMode) = viewModelScope.launch {
        val current = uiState.value.preferences.enabledReviewModes.toMutableSet()
        if (mode in current) {
            if (current.size > 1) current.remove(mode)
        } else {
            current.add(mode)
        }
        prefsRepo.setEnabledReviewModes(current)
    }

    fun sendTestNotification(onResult: (String) -> Unit) {
        viewModelScope.launch {
            val prefs = prefsRepo.getPreferences()
            val ok = reminderScheduler.sendTestNotification(prefs)
            onResult(
                if (ok) "اعلان آزمایشی ارسال شد."
                else "مجوز اعلان فعال نیست. ابتدا دسترسی اعلان را صادر کنید."
            )
        }
    }

    fun exportBackup(uri: Uri, includeSettings: Boolean, onResult: (String) -> Unit) {
        viewModelScope.launch {
            when (val res = backupManager.exportToUri(uri, includeSettings)) {
                is BackupResult.ExportSuccess ->
                    onResult("نسخه پشتیبان با موفقیت ذخیره شد (${res.itemsCount.toFa()} مورد).")
                is BackupResult.Failure -> onResult(res.messageFa)
                else -> Unit
            }
        }
    }

    fun importBackup(
        uri: Uri,
        mode: BackupRestoreMode,
        restoreSettings: Boolean,
        onResult: (String) -> Unit
    ) {
        viewModelScope.launch {
            when (val res = backupManager.importFromUri(uri, mode, restoreSettings)) {
                is BackupResult.ImportSuccess -> {
                    val prefs = prefsRepo.getPreferences()
                    reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = true)
                    _reminderHealth.value = reminderScheduler.getReminderHealth()
                    onResult("بازیابی کامل شد: ${res.progressRestored.toFa()} وضعیت، ${res.customWordsRestored.toFa()} واژه شخصی و ${res.notesRestored.toFa()} یادداشت.")
                }
                is BackupResult.Failure -> onResult(res.messageFa)
                else -> Unit
            }
        }
    }

    fun resetAllProgress(onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repo.resetAllProgress()
            val prefs = prefsRepo.getPreferences()
            _dailySummary.value = repo.ensureDailyPlanForToday(prefs.dailyNewWords, prefs.startingLevel)
            reminderScheduler.ensureGlobalSchedule(prefs, forceRegenerate = true)
            _reminderHealth.value = reminderScheduler.getReminderHealth()
            onDone()
        }
    }

    override fun onCleared() {
        super.onCleared()
        // PronunciationManager is owned by the Application-level AppContainer.
        // Do not shut it down when this Activity-scoped ViewModel is cleared.
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
