package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.backup.BackupRestoreMode
import com.example.notifications.ReminderScheduler
import com.example.ui.MainViewModel
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LearningScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ReviewScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.WordDetailsScreen
import com.example.ui.screens.WordListScreen
import com.example.ui.theme.RoozVazheTheme
import kotlinx.coroutines.launch

private enum class AppTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    REVIEW(R.string.nav_review, Icons.Rounded.Quiz, Icons.Outlined.Quiz),
    WORDS(R.string.nav_words, Icons.Rounded.Book, Icons.Outlined.Book),
    STATS(R.string.nav_stats, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as RoozVazheApp).container
        val openWordId = intent?.getStringExtra(ReminderScheduler.EXTRA_OPEN_WORD_ID)
        val openReview = intent?.getBooleanExtra(ReminderScheduler.EXTRA_OPEN_REVIEW, false) ?: false

        setContent {
            val viewModel: MainViewModel = viewModel(factory = MainViewModel.Factory(container))
            RoozVazheRoot(
                viewModel = viewModel,
                initialOpenWordId = openWordId,
                initialOpenReview = openReview
            )
        }
    }
}

@Composable
private fun RoozVazheRoot(
    viewModel: MainViewModel,
    initialOpenWordId: String?,
    initialOpenReview: Boolean
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val placementState by viewModel.placementState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var currentTab by remember { mutableStateOf(if (initialOpenReview) AppTab.REVIEW else AppTab.HOME) }
    var activeWordDetailId by remember { mutableStateOf(initialOpenWordId) }
    var showLearningScreen by remember { mutableStateOf(false) }
    var showAboutScreen by remember { mutableStateOf(false) }

    var pendingExportIncludeSettings by remember { mutableStateOf(true) }
    var pendingImportMode by remember { mutableStateOf(BackupRestoreMode.MERGE) }
    var pendingImportRestoreSettings by remember { mutableStateOf(true) }

    fun showMessage(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    fun pronounce(text: String) {
        viewModel.speakWord(text)
        val state = viewModel.uiState.value.ttsState
        val message = when (state) {
            is com.example.tts.TtsState.OfflineVoiceUnavailable ->
                "داده صوتی آفلاین نصب نیست؛ برای راهنمای نصب، تنظیمات TTS را باز کنید."
            is com.example.tts.TtsState.EnglishVoiceUnavailable ->
                "صدای انگلیسی انتخاب‌شده در موتور TTS موجود نیست؛ تنظیمات TTS را بررسی کنید."
            is com.example.tts.TtsState.EngineUnavailable ->
                "موتور تبدیل متن به گفتار در دسترس نیست؛ تنظیمات TTS را بررسی کنید."
            is com.example.tts.TtsState.GenericEnglishAvailable ->
                "صدای عمومی انگلیسی استفاده می‌شود؛ تطابق دقیق لهجه انتخاب‌شده تأیید نشده است."
            else -> null
        }
        if (message != null) {
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = message,
                    actionLabel = "تنظیمات TTS",
                    withDismissAction = true
                )
                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                    currentTab = AppTab.SETTINGS
                    activeWordDetailId = null
                    showLearningScreen = false
                    showAboutScreen = false
                }
            }
        }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshReminderHealth()
        showMessage(if (granted) "مجوز اعلان صادر شد." else "مجوز اعلان صادر نشد.")
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri, pendingExportIncludeSettings) { showMessage(it) }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackup(uri, pendingImportMode, pendingImportRestoreSettings) { showMessage(it) }
        }
    }

    fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.refreshReminderHealth()
        }
    }

    LaunchedEffect(uiState.isReady) {
        if (uiState.isReady) {
            viewModel.refreshReminderHealth()
        }
    }

    RoozVazheTheme(preferences = uiState.preferences) {
        if (!uiState.isReady) {
            Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }
            return@RoozVazheTheme
        }

        if (!uiState.preferences.onboardingCompleted) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { padding ->
                Box(modifier = Modifier.padding(padding)) {
                    OnboardingScreen(
                        placementState = placementState,
                        onStartPlacementTest = { viewModel.startPlacementTest() },
                        onAnswerPlacement = { id, correct -> viewModel.answerPlacementQuestion(id, correct) },
                        onDismissPlacement = { viewModel.dismissPlacementTest() },
                        onRequestNotificationPermission = { requestNotificationPermission() },
                        onSendTestNotification = { viewModel.sendTestNotification { showMessage(it) } },
                        onComplete = { lvl, daily, startMin, endMin, accent ->
                            viewModel.completeOnboarding(lvl, daily, startMin, endMin, accent) {
                                showMessage("خوش آمدید! برنامه روزانه شما آماده شد.")
                            }
                        }
                    )
                }
            }
            return@RoozVazheTheme
        }

        val detailWord = activeWordDetailId?.let { id -> uiState.allWords.firstOrNull { it.id == id } }
        val isExpanded = LocalConfiguration.current.screenWidthDp >= 720

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!isExpanded && detailWord == null && !showLearningScreen && !showAboutScreen) {
                    NavigationBar {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                if (isExpanded && detailWord == null && !showLearningScreen && !showAboutScreen) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when {
                        detailWord != null -> {
                            WordDetailsScreen(
                                word = detailWord,
                                onBack = { activeWordDetailId = null },
                                onPronounce = { pronounce(it) },
                                onMarkLearned = { viewModel.markLearned(it) { showMessage("واژه به لیست یادگرفته‌شده اضافه شد.") } },
                                onMarkAlreadyKnown = { viewModel.markAlreadyKnown(it) { showMessage("واژه به عنوان مسلط‌شده ثبت شد.") } },
                                onSuspend = { viewModel.suspendWord(it) { showMessage("واژه معلق شد.") } },
                                onResume = { viewModel.resumeWord(it) { showMessage("واژه به وضعیت قبلی بازگشت.") } },
                                onUndo = { viewModel.undoWordTransition(it) { showMessage(it) } },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onSaveNote = { id, note -> viewModel.saveNote(id, note) },
                                onUpdateCustomWord = { id, en, fa, ph, pos, cat, lvl, ex, ok, err ->
                                    viewModel.updateCustomWord(id, en, fa, ph, pos, cat, lvl, ex, ok, err)
                                },
                                onDeleteCustomWord = { id, ok, err ->
                                    viewModel.deleteCustomWord(id, ok, err)
                                },
                                onShowMessage = { showMessage(it) }
                            )
                        }

                        showLearningScreen -> {
                            LearningScreen(
                                pendingWords = uiState.pendingWords,
                                lastUndoWordId = uiState.lastUndoWordId,
                                onBack = { showLearningScreen = false },
                                onPronounce = { pronounce(it) },
                                onMarkLearned = { viewModel.markLearned(it) },
                                onMarkAlreadyKnown = { viewModel.markAlreadyKnown(it) },
                                onSuspend = { viewModel.suspendWord(it) },
                                onUndo = { viewModel.undoWordTransition(it) { showMessage(it) } }
                            )
                        }

                        showAboutScreen -> {
                            AboutScreen(onBack = { showAboutScreen = false })
                        }

                        currentTab == AppTab.HOME -> {
                            HomeScreen(
                                uiState = uiState,
                                onOpenLearningSession = { showLearningScreen = true },
                                onOpenReview = { currentTab = AppTab.REVIEW },
                                onOpenWordDetail = { activeWordDetailId = it },
                                onMarkLearned = { viewModel.markLearned(it) },
                                onUndoLast = { viewModel.undoWordTransition(it) { showMessage(it) } },
                                onPronounce = { pronounce(it) },
                                onOpenReminderSettings = { currentTab = AppTab.SETTINGS }
                            )
                        }

                        currentTab == AppTab.REVIEW -> {
                            ReviewScreen(
                                dueCount = uiState.dueReviewWords.size,
                                enabledModes = uiState.preferences.enabledReviewModes,
                                onToggleMode = { viewModel.toggleReviewMode(it) },
                                onBuildSession = { lastId -> viewModel.buildReviewSession(lastWordId = lastId) },
                                onRecordAnswer = { id, ok, mode, cb -> viewModel.recordReviewAnswer(id, ok, mode, cb) },
                                onPronounce = { pronounce(it) }
                            )
                        }

                        currentTab == AppTab.WORDS -> {
                            WordListScreen(
                                allWords = uiState.allWords,
                                onOpenWordDetail = { activeWordDetailId = it },
                                onPronounce = { pronounce(it) },
                                onAddCustomWord = { en, fa, ph, pos, cat, lvl, ex, ok, err ->
                                    viewModel.addCustomWord(en, fa, ph, pos, cat, lvl, ex, ok, err)
                                },
                                onShowMessage = { showMessage(it) }
                            )
                        }

                        currentTab == AppTab.STATS -> {
                            StatsScreen(
                                stats = uiState.stats,
                                onOpenWordDetail = { activeWordDetailId = it }
                            )
                        }

                        currentTab == AppTab.SETTINGS -> {
                            SettingsScreen(
                                preferences = uiState.preferences,
                                ttsState = uiState.ttsState,
                                reminderHealth = uiState.reminderHealth,
                                onSetDailyNewWords = { viewModel.setDailyNewWords(it) },
                                onSetStartingLevel = { viewModel.setStartingLevel(it) },
                                onSetActiveHours = { s, e -> viewModel.setActiveHours(s, e) },
                                onSetRemindersPerDay = { viewModel.setRemindersPerDay(it) },
                                onSetRemindersEnabled = { viewModel.setRemindersEnabled(it) },
                                onSetReminderSound = { viewModel.setReminderSound(it) },
                                onSetReminderVibration = { viewModel.setReminderVibration(it) },
                                onTogglePauseToday = { viewModel.togglePauseToday() },
                                onSetReviewsDueNotifEnabled = { viewModel.setReviewsDueNotificationEnabled(it) },
                                onRequestNotificationPermission = { requestNotificationPermission() },
                                onSendTestNotification = { viewModel.sendTestNotification { showMessage(it) } },
                                onSetTtsAccent = { viewModel.setTtsAccent(it) },
                                onSetTtsSpeed = { viewModel.setTtsSpeed(it) },
                                onOpenInstallTts = { viewModel.openInstallTtsVoice() },
                                onSetThemeMode = { viewModel.setThemeMode(it) },
                                onSetColorTheme = { viewModel.setColorTheme(it) },
                                onSetDynamicColor = { viewModel.setDynamicColorEnabled(it) },
                                onSetGlobalTextScale = { viewModel.setGlobalTextScale(it) },
                                onSetVocabTextScale = { viewModel.setVocabTextScale(it) },
                                onSetExampleTextScale = { viewModel.setExampleTextScale(it) },
                                onExportBackup = { includeSettings ->
                                    pendingExportIncludeSettings = includeSettings
                                    exportBackupLauncher.launch("roozvazhe_backup.json")
                                },
                                onImportBackup = { mode, restoreSettings ->
                                    pendingImportMode = mode
                                    pendingImportRestoreSettings = restoreSettings
                                    importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                onResetProgress = {
                                    viewModel.resetAllProgress { showMessage("تمام پیشرفت یادگیری بازنشانی شد.") }
                                },
                                onOpenAbout = { showAboutScreen = true }
                            )
                        }
                    }
                }
            }
        }
    }
}
