package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.backup.BackupRestoreMode
import com.example.data.model.AppColorTheme
import com.example.data.model.CefrLevel
import com.example.data.model.ThemeMode
import com.example.data.model.TtsAccent
import com.example.data.model.TtsSpeed
import com.example.data.model.UserPreferences
import com.example.domain.TehranJalaliCalendar
import com.example.domain.toFa
import com.example.notifications.ReminderHealthSnapshot
import com.example.tts.TtsState
import com.example.ui.components.LtrTextBlock
import com.example.ui.theme.LocalExtendedTypography
import com.example.ui.theme.RoozDimens
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    ttsState: TtsState,
    reminderHealth: ReminderHealthSnapshot?,
    onSetDailyNewWords: (Int) -> Unit,
    onSetStartingLevel: (CefrLevel) -> Unit,
    onSetActiveHours: (Int, Int) -> Unit,
    onSetRemindersPerDay: (Int) -> Unit,
    onSetRemindersEnabled: (Boolean) -> Unit,
    onSetReminderSound: (Boolean) -> Unit,
    onSetReminderVibration: (Boolean) -> Unit,
    onTogglePauseToday: () -> Unit,
    onSetReviewsDueNotifEnabled: (Boolean) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onSetTtsAccent: (TtsAccent) -> Unit,
    onSetTtsSpeed: (TtsSpeed) -> Unit,
    onOpenInstallTts: () -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetColorTheme: (AppColorTheme) -> Unit,
    onSetDynamicColor: (Boolean) -> Unit,
    onSetGlobalTextScale: (Float) -> Unit,
    onSetVocabTextScale: (Float) -> Unit,
    onSetExampleTextScale: (Float) -> Unit,
    onExportBackup: (Boolean) -> Unit,
    onImportBackup: (BackupRestoreMode, Boolean) -> Unit,
    onResetProgress: () -> Unit,
    onOpenAbout: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalExtendedTypography.current
    val today = TehranJalaliCalendar.tehranEpochDay()
    val pausedToday = preferences.pausedForTehranEpochDay == today

    var includeSettingsInBackup by remember { mutableStateOf(true) }
    var restoreSettingsInImport by remember { mutableStateOf(true) }
    var showImportModeDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var selectedBrand by remember { mutableStateOf("Samsung") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(RoozDimens.screenMargin),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp),
            verticalArrangement = Arrangement.spacedBy(RoozDimens.cardGap)
        ) {
            Text("تنظیمات", style = ext.headlineEmphasized)

            // 1. Learning Settings
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Text("برنامه یادگیری", style = MaterialTheme.typography.titleMedium)
                    Text("واژه‌های جدید روزانه: ${preferences.dailyNewWords.toFa()}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = preferences.dailyNewWords.toFloat(),
                        onValueChange = { onSetDailyNewWords(it.roundToInt().coerceIn(1, 20)) },
                        valueRange = 1f..20f,
                        steps = 18
                    )
                    Text("سطح شروع:", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                        CefrLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = preferences.startingLevel == lvl,
                                onClick = { onSetStartingLevel(lvl) },
                                label = { Text(lvl.code) }
                            )
                        }
                    }
                }
            }

            // 2. Reminders & Health
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Text("یادآوری‌ها و اعلان‌ها", style = MaterialTheme.typography.titleMedium)
                    SettingSwitchRow("فعال بودن یادآوری واژگان", preferences.remindersEnabled, onSetRemindersEnabled)
                    SettingSwitchRow("صدای اعلان", preferences.reminderSoundEnabled, onSetReminderSound)
                    SettingSwitchRow("لرزش اعلان", preferences.reminderVibrationEnabled, onSetReminderVibration)
                    SettingSwitchRow("توقف موقت فقط برای امروز", pausedToday) { onTogglePauseToday() }
                    SettingSwitchRow(
                        "اعلان روزانه مرورهای سررسید (حداکثر ۱ بار در روز)",
                        preferences.reviewsDueNotificationEnabled,
                        onSetReviewsDueNotifEnabled
                    )

                    Text(
                        "تعداد یادآوری روزانه: ${preferences.remindersPerDay.toFa()} نوبت (فاصله حداقل ۴۵ دقیقه)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = preferences.remindersPerDay.toFloat(),
                        onValueChange = { onSetRemindersPerDay(it.roundToInt().coerceIn(1, 12)) },
                        valueRange = 1f..12f,
                        steps = 10
                    )

                    val startH = preferences.activeStartMinutes / 60
                    val endH = preferences.activeEndMinutes / 60
                    Text(
                        "ساعات فعال (تهران): ${TehranJalaliCalendar.formatMinutesFa(preferences.activeStartMinutes)} تا ${TehranJalaliCalendar.formatMinutesFa(preferences.activeEndMinutes)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = startH.toFloat(),
                        onValueChange = {
                            val newStart = it.roundToInt().coerceIn(0, 22) * 60
                            val newEnd = preferences.activeEndMinutes.coerceAtLeast((newStart + 60).coerceAtMost(23 * 60 + 59))
                            onSetActiveHours(newStart, newEnd)
                        },
                        valueRange = 0f..22f,
                        steps = 21
                    )
                    Slider(
                        value = endH.toFloat(),
                        onValueChange = {
                            val newEnd = it.roundToInt().coerceAtLeast(startH + 1).coerceAtMost(23) * 60
                            onSetActiveHours(preferences.activeStartMinutes, newEnd)
                        },
                        valueRange = 1f..23f,
                        steps = 21
                    )

                    // Reminder health panel
                    reminderHealth?.let { h ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(RoozDimens.sm),
                                verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)
                            ) {
                                Text("وضعیت سلامت یادآورها", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "• مجوز اعلان: ${if (h.notificationPermissionGranted && h.notificationsEnabledInSystem) "فعال" else "غیرفعال"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "• آلارم دقیق: ${if (h.exactAlarmAllowed) "مجاز" else "تقریبی (سیستم ممکن است با تأخیر ارسال کند)"}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                h.nextReminderUtcMillis?.let { nextTs ->
                                    Text(
                                        "• نوبت بعدی: ${TehranJalaliCalendar.formatRelativeTimeFa(nextTs)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                h.scheduleNoticeFa?.let { notice ->
                                    Text(notice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)) {
                        OutlinedButton(onClick = onRequestNotificationPermission) {
                            Text("مجوز اعلان")
                        }
                        OutlinedButton(
                            onClick = onSendTestNotification,
                            modifier = Modifier.testTag("test_notification_button")
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                            Spacer(modifier = Modifier.size(RoozDimens.xs))
                            Text("آزمایش")
                        }
                    }

                    // OEM Battery Optimization Guidance
                    Text("راهنمای جلوگیری از بسته شدن اعلان توسط گوشی", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                        listOf("Samsung", "Xiaomi", "Redmi", "POCO", "سایر").forEach { brand ->
                            FilterChip(
                                selected = selectedBrand == brand,
                                onClick = { selectedBrand = brand },
                                label = { Text(brand) }
                            )
                        }
                    }
                    val guideText = when (selectedBrand) {
                        "Samsung" -> "تنظیمات ← برنامه‌ها ← روزواژه ← باتری ← گزینه «نامحدود (Unrestricted)» را انتخاب کنید."
                        "Xiaomi", "Redmi", "POCO" -> "تنظیمات ← برنامه‌ها ← مدیریت برنامه‌ها ← روزواژه ← صرفه‌جویی باتری ← «بدون محدودیت (No restrictions)» و Autostart را فعال کنید."
                        else -> "تنظیمات ← باتری ← بهینه‌سازی باتری ← برنامه روزواژه را از فهرست بهینه‌سازی خارج کنید."
                    }
                    Text(guideText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                        }
                    }) {
                        Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null)
                        Spacer(modifier = Modifier.size(RoozDimens.xs))
                        Text("باز کردن تنظیمات باتری")
                    }
                }
            }

            // 3. Pronunciation (TTS)
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Text("تلفظ صوتی (TTS)", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "وضعیت: ${ttsState.labelFa}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (ttsState is TtsState.Ready || ttsState is TtsState.Speaking)
                            MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    if (ttsState is TtsState.OfflineVoiceUnavailable ||
                        ttsState is TtsState.EnglishVoiceUnavailable ||
                        ttsState is TtsState.GenericEnglishAvailable
                    ) {
                        Text(
                            when (ttsState) {
                                is TtsState.OfflineVoiceUnavailable ->
                                    "برای پخش بدون اینترنت، داده صوتی انگلیسی باید در موتور تبدیل متن به گفتار گوشی نصب باشد. وارد تنظیمات TTS شوید و صدای English (United States) را دانلود کنید؛ سپس به روزواژه برگردید."
                                is TtsState.EnglishVoiceUnavailable ->
                                    "موتور فعلی از زبان یا لهجه انتخاب‌شده پشتیبانی نمی‌کند. موتور پیش‌فرض و زبان‌های انگلیسی نصب‌شده را در تنظیمات TTS بررسی کنید."
                                is TtsState.GenericEnglishAvailable ->
                                    "صدای عمومی انگلیسی قابل استفاده است، اما تطابق دقیق لهجه انتخاب‌شده تضمین نشده است."
                                else -> ""
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(onClick = onOpenInstallTts) {
                            Text("راهنمای تنظیمات و نصب صدای TTS")
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                        TtsAccent.entries.forEach { accent ->
                            FilterChip(
                                selected = preferences.ttsAccent == accent,
                                onClick = { onSetTtsAccent(accent) },
                                label = { Text(accent.labelFa) }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                        TtsSpeed.entries.forEach { speed ->
                            FilterChip(
                                selected = preferences.ttsSpeed == speed,
                                onClick = { onSetTtsSpeed(speed) },
                                label = { Text(speed.labelFa) }
                            )
                        }
                    }
                    OutlinedButton(onClick = onOpenInstallTts) {
                        Text("باز کردن تنظیمات موتور TTS و داده‌های صوتی")
                    }
                }
            }

            // 4. Appearance & Live Typography Preview
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Text("ظاهر و اندازه‌ نوشته‌ها", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.labelFa) }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                        AppColorTheme.entries.forEach { color ->
                            FilterChip(
                                selected = preferences.colorTheme == color,
                                onClick = { onSetColorTheme(color) },
                                label = { Text(color.labelFa) }
                            )
                        }
                    }
                    SettingSwitchRow("رنگ پویا (Material You در اندروید ۱۲+)", preferences.dynamicColorEnabled, onSetDynamicColor)

                    Text("مقیاس کلی متن: ${(preferences.globalTextScale * 100).roundToInt().toFa()}٪", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = preferences.globalTextScale,
                        onValueChange = { onSetGlobalTextScale(it) },
                        valueRange = 0.8f..1.5f
                    )
                    Text("مقیاس واژه انگلیسی: ${(preferences.vocabTextScale * 100).roundToInt().toFa()}٪", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = preferences.vocabTextScale,
                        onValueChange = { onSetVocabTextScale(it) },
                        valueRange = 0.8f..1.5f
                    )
                    Text("مقیاس مثال‌ها: ${(preferences.exampleTextScale * 100).roundToInt().toFa()}٪", style = MaterialTheme.typography.bodySmall)
                    Slider(
                        value = preferences.exampleTextScale,
                        onValueChange = { onSetExampleTextScale(it) },
                        valueRange = 0.8f..1.5f
                    )

                    // Live preview
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(RoozDimens.sm), verticalArrangement = Arrangement.spacedBy(RoozDimens.xs)) {
                            Text("پیش‌نمایش زنده", style = MaterialTheme.typography.labelMedium)
                            LtrTextBlock { Text("improve", style = ext.vocabWordCard, color = MaterialTheme.colorScheme.primary) }
                            Text("بهبود دادن، بهتر شدن", style = MaterialTheme.typography.bodyLarge)
                            LtrTextBlock { Text("I want to improve my English.", style = ext.exampleEn) }
                            Text("می‌خواهم انگلیسی‌ام را بهتر کنم.", style = ext.exampleFa, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // 5. Data, Backup & Restore
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(RoozDimens.md),
                    verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)
                ) {
                    Text("پشتیبان‌گیری و بازیابی (آفلاین)", style = MaterialTheme.typography.titleMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeSettingsInBackup, onCheckedChange = { includeSettingsInBackup = it })
                        Text("شامل تنظیمات ظاهری و یادآوری در خروجی", style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)) {
                        Button(
                            onClick = { onExportBackup(includeSettingsInBackup) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null)
                            Spacer(modifier = Modifier.size(RoozDimens.xs))
                            Text("پشتیبان‌گیری")
                        }
                        OutlinedButton(
                            onClick = { showImportModeDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null)
                            Spacer(modifier = Modifier.size(RoozDimens.xs))
                            Text("بازیابی")
                        }
                    }
                    TextButton(onClick = { showResetDialog = true }) {
                        Text("بازنشانی کامل پیشرفت یادگیری", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // 6. About
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(RoozDimens.md),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RoozDimens.sm)) {
                        Icon(Icons.Rounded.Info, contentDescription = null)
                        Text("درباره روزواژه و حریم خصوصی", style = MaterialTheme.typography.titleSmall)
                    }
                    TextButton(onClick = onOpenAbout) { Text("مشاهده") }
                }
            }
        }
    }

    if (showImportModeDialog) {
        AlertDialog(
            onDismissRequest = { showImportModeDialog = false },
            title = { Text("انتخاب روش بازیابی") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(RoozDimens.sm)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = restoreSettingsInImport, onCheckedChange = { restoreSettingsInImport = it })
                        Text("بازیابی تنظیمات برنامه")
                    }
                    Text(
                        "در حالت جایگزینی، فقط اطلاعات کاربر جایگزین می‌شود و ۵۰۰ واژه اصلی برنامه دست‌نخورده می‌مانند.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showImportModeDialog = false
                    onImportBackup(BackupRestoreMode.MERGE, restoreSettingsInImport)
                }) { Text("ادغام") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImportModeDialog = false
                    onImportBackup(BackupRestoreMode.REPLACE, restoreSettingsInImport)
                }) { Text("جایگزینی", color = MaterialTheme.colorScheme.error) }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("بازنشانی پیشرفت") },
            text = { Text("تمام وضعیت‌های یادگیری، سابقه مرور، نشان‌شده‌ها و یادداشت‌ها پاک می‌شوند. واژه‌های اصلی باقی می‌مانند.") },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    onResetProgress()
                }) { Text("بازنشانی", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
