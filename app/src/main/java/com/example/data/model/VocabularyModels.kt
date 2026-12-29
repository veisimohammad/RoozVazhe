package com.example.data.model

import com.example.domain.LearningState
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class CefrLevel(val code: String, val labelFa: String) {
    A1("A1", "مبتدی (A1)"),
    A2("A2", "پایه (A2)"),
    B1("B1", "متوسط (B1)"),
    B2("B2", "فرامتوسط (B2)");

    companion object {
        fun fromCode(code: String): CefrLevel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: A1
    }
}

enum class VocabCategory(val code: String, val labelFa: String) {
    DAILY("daily", "روزمره"),
    FAMILY("family", "خانواده"),
    HOME("home", "خانه"),
    FOOD("food", "خوراک"),
    TIME("time", "زمان"),
    EDUCATION("education", "آموزش"),
    WORK("work", "کار و حرفه"),
    TRAVEL("travel", "سفر"),
    NATURE("nature", "طبیعت"),
    WEATHER("weather", "آب‌وهوا"),
    HEALTH("health", "سلامت"),
    TECHNOLOGY("technology", "فناوری"),
    SHOPPING("shopping", "خرید"),
    EMOTION("emotion", "احساسات"),
    COMMUNICATION("communication", "ارتباطات"),
    HOBBY("hobby", "سرگرمی"),
    SOCIETY("society", "جامعه"),
    ABSTRACT("abstract", "مفاهیم انتزاعی");

    companion object {
        fun fromCode(code: String): VocabCategory =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: DAILY
    }
}

enum class ThemeMode(val labelFa: String) {
    SYSTEM("سیستم"),
    LIGHT("روشن"),
    DARK("تاریک"),
    AMOLED("آمولد سیاه")
}

enum class AppColorTheme(val labelFa: String) {
    BLUE("آبی"),
    GREEN("سبز"),
    PURPLE("بنفش"),
    ORANGE("نارنجی"),
    RED("قرمز"),
    TEAL("فیروزه‌ای")
}

enum class TtsAccent(val languageTag: String, val labelFa: String) {
    US("en-US", "آمریکایی (en-US)"),
    UK("en-GB", "بریتانیایی (en-GB)")
}

enum class TtsSpeed(val rate: Float, val labelFa: String) {
    NORMAL(0.95f, "سرعت عادی"),
    SLOW(0.72f, "سرعت آهسته")
}

enum class ReviewMode(val code: String, val labelFa: String) {
    FLASHCARD("FLASHCARD", "فلش‌کارت"),
    MULTIPLE_CHOICE("MULTIPLE_CHOICE", "چهارگزینه‌ای"),
    EN_TO_FA("EN_TO_FA", "ترجمه انگلیسی به فارسی"),
    FA_TO_EN("FA_TO_EN", "ترجمه فارسی به انگلیسی"),
    LISTENING("LISTENING", "شنیداری"),
    SPELLING("SPELLING", "املا و نوشتار");

    companion object {
        fun fromCode(code: String): ReviewMode =
            entries.firstOrNull { it.code == code } ?: FLASHCARD
    }
}

enum class WordSortOrder(val labelFa: String) {
    LEVEL_ASC("سطح (آسان به سخت)"),
    ALPHA_ASC("حروف الفبا (A–Z)"),
    STATUS("وضعیت یادگیری"),
    DIFFICULT("دشوارترین‌ها")
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val startingLevel: CefrLevel = CefrLevel.A1,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val colorTheme: AppColorTheme = AppColorTheme.BLUE,
    val dynamicColorEnabled: Boolean = false,
    val globalTextScale: Float = 1.0f,
    val vocabTextScale: Float = 1.0f,
    val exampleTextScale: Float = 1.0f,
    val dailyNewWords: Int = 5,
    val activeStartMinutes: Int = 9 * 60, // 09:00 Asia/Tehran
    val activeEndMinutes: Int = 21 * 60,  // 21:00 Asia/Tehran
    val remindersPerDay: Int = 6,
    val remindersEnabled: Boolean = true,
    val reminderSoundEnabled: Boolean = true,
    val reminderVibrationEnabled: Boolean = true,
    val pausedForTehranEpochDay: Long = -1L,
    val reviewsDueNotificationEnabled: Boolean = true,
    val lastReviewsDueNotifEpochDay: Long = -1L,
    val ttsAccent: TtsAccent = TtsAccent.US,
    val ttsSpeed: TtsSpeed = TtsSpeed.NORMAL,
    val enabledReviewModes: Set<ReviewMode> = ReviewMode.entries.toSet(),
    val installedDatasetVersion: Int = 0,
    val batteryTipDismissed: Boolean = false,
    val lastScheduleNoticeFa: String? = null
)

data class ExamplePair(
    val en: String,
    val fa: String
)

/**
 * Unified read-model projection derived strictly from normalized Room tables.
 */
data class VocabItem(
    val id: String,
    val isCustom: Boolean,
    val word: String,
    val meaningFa: String,
    val phonetic: String,
    val posFa: String,
    val category: String,
    val level: String,
    val examples: List<ExamplePair>,
    val state: LearningState,
    val srsStage: Int,
    val nextReviewEpochDay: Long?,
    val learnedAtUtcMillis: Long?,
    val lastReviewedUtcMillis: Long?,
    val lastRemindedUtcMillis: Long?,
    val totalCorrect: Int,
    val totalWrong: Int,
    val hasUndo: Boolean,
    val isFavorite: Boolean,
    val noteText: String,
    val preSuspendState: LearningState? = null
)

@JsonClass(generateAdapter = true)
data class JsonExampleDto(
    @Json(name = "en") val en: String,
    @Json(name = "fa") val fa: String
)

@JsonClass(generateAdapter = true)
data class JsonVocabEntryDto(
    @Json(name = "id") val id: String,
    @Json(name = "word") val word: String,
    @Json(name = "meaning_fa") val meaningFa: String,
    @Json(name = "phonetic") val phonetic: String,
    @Json(name = "pos_fa") val posFa: String,
    @Json(name = "category") val category: String,
    @Json(name = "examples") val examples: List<JsonExampleDto>,
    @Json(name = "level") val level: String
)

object VocabDatasetConfig {
    const val CURRENT_DATASET_VERSION = 2
}
