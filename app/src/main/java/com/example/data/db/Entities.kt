package com.example.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bundled_words",
    indices = [
        Index(value = ["wordKey"], unique = true),
        Index(value = ["level"]),
        Index(value = ["category"]),
        Index(value = ["meaningNormalized"])
    ]
)
data class BundledWordEntity(
    @PrimaryKey val id: String, // Stable ID e.g. "a1_0001"
    val word: String,
    val wordKey: String,
    val meaningFa: String,
    val meaningNormalized: String,
    val phonetic: String,
    val posFa: String,
    val category: String,
    val level: String,
    val datasetVersion: Int
)

@Entity(
    tableName = "custom_words",
    indices = [
        Index(value = ["wordKey"], unique = true),
        Index(value = ["level"]),
        Index(value = ["category"]),
        Index(value = ["meaningNormalized"])
    ]
)
data class CustomWordEntity(
    @PrimaryKey val id: String, // e.g. "custom_<uuid>"
    val word: String,
    val wordKey: String,
    val meaningFa: String,
    val meaningNormalized: String,
    val phonetic: String,
    val posFa: String,
    val category: String,
    val level: String,
    val createdAtUtcMillis: Long
)

@Entity(
    tableName = "word_examples",
    indices = [Index(value = ["ownerId", "sortOrder"], unique = true)]
)
data class ExampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerId: String,
    val isCustom: Boolean,
    val sortOrder: Int,
    val en: String,
    val fa: String
)

@Entity(
    tableName = "learning_progress",
    indices = [
        Index(value = ["state"]),
        Index(value = ["nextReviewEpochDay"]),
        Index(value = ["lastRemindedUtcMillis"])
    ]
)
data class LearningProgressEntity(
    @PrimaryKey val wordId: String,
    val isCustom: Boolean,
    val state: String, // NEW, PENDING, LEARNED, MASTERED, SUSPENDED
    val srsStage: Int = 0,
    val nextReviewEpochDay: Long? = null,
    val learnedAtUtcMillis: Long? = null,
    val lastReviewedUtcMillis: Long? = null,
    val lastRemindedUtcMillis: Long? = null,
    val totalCorrect: Int = 0,
    val totalWrong: Int = 0,
    val preSuspendState: String? = null,
    val preSuspendStage: Int? = null,
    val preSuspendNextReviewEpochDay: Long? = null,
    val lastUndoSnapshot: String? = null
)

@Entity(
    tableName = "daily_assignments",
    primaryKeys = ["tehranEpochDay", "wordId"],
    indices = [Index(value = ["wordId"])]
)
data class DailyAssignmentEntity(
    val tehranEpochDay: Long,
    val wordId: String,
    val isCustom: Boolean,
    val assignedAtUtcMillis: Long
)

@Entity(
    tableName = "reminder_records",
    indices = [Index(value = ["tehranEpochDay"]), Index(value = ["triggerAtUtcMillis"])]
)
data class ReminderRecordEntity(
    @PrimaryKey val requestCode: Int,
    val triggerAtUtcMillis: Long,
    val tehranEpochDay: Long,
    val delivered: Boolean = false,
    val isSnooze: Boolean = false,
    val snoozeWordId: String? = null,
    val deliveredWordId: String? = null,
    val laterUsed: Boolean = false
)

@Entity(
    tableName = "review_history",
    indices = [Index(value = ["wordId"]), Index(value = ["tehranEpochDay"])]
)
data class ReviewHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val wordId: String,
    val isCustom: Boolean,
    val tehranEpochDay: Long,
    val reviewedAtUtcMillis: Long,
    val reviewMode: String,
    val isCorrect: Boolean,
    val previousStage: Int,
    val newStage: Int
)

@Entity(tableName = "personal_notes")
data class PersonalNoteEntity(
    @PrimaryKey val wordId: String,
    val isCustom: Boolean,
    val noteText: String,
    val updatedAtUtcMillis: Long
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val wordId: String,
    val isCustom: Boolean,
    val addedAtUtcMillis: Long
)
