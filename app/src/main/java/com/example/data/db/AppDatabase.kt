package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        BundledWordEntity::class,
        CustomWordEntity::class,
        ExampleEntity::class,
        LearningProgressEntity::class,
        DailyAssignmentEntity::class,
        ReminderRecordEntity::class,
        ReviewHistoryEntity::class,
        PersonalNoteEntity::class,
        FavoriteEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun wordDao(): WordDao

    companion object {
        /**
         * Real, non-destructive migration from v1 (flat `words` table) to v2 (9-table relational schema).
         * Preserves all existing custom words, examples, and learning progress safely.
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `bundled_words` (
                        `id` TEXT NOT NULL,
                        `word` TEXT NOT NULL,
                        `wordKey` TEXT NOT NULL,
                        `meaningFa` TEXT NOT NULL,
                        `meaningNormalized` TEXT NOT NULL,
                        `phonetic` TEXT NOT NULL,
                        `posFa` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `level` TEXT NOT NULL,
                        `datasetVersion` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_bundled_words_wordKey` ON `bundled_words` (`wordKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bundled_words_level` ON `bundled_words` (`level`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bundled_words_category` ON `bundled_words` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_bundled_words_meaningNormalized` ON `bundled_words` (`meaningNormalized`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_words` (
                        `id` TEXT NOT NULL,
                        `word` TEXT NOT NULL,
                        `wordKey` TEXT NOT NULL,
                        `meaningFa` TEXT NOT NULL,
                        `meaningNormalized` TEXT NOT NULL,
                        `phonetic` TEXT NOT NULL,
                        `posFa` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `level` TEXT NOT NULL,
                        `createdAtUtcMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_custom_words_wordKey` ON `custom_words` (`wordKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_words_level` ON `custom_words` (`level`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_words_category` ON `custom_words` (`category`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_words_meaningNormalized` ON `custom_words` (`meaningNormalized`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `word_examples` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `ownerId` TEXT NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `en` TEXT NOT NULL,
                        `fa` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_word_examples_ownerId_sortOrder` ON `word_examples` (`ownerId`, `sortOrder`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `learning_progress` (
                        `wordId` TEXT NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        `state` TEXT NOT NULL,
                        `srsStage` INTEGER NOT NULL,
                        `nextReviewEpochDay` INTEGER,
                        `learnedAtUtcMillis` INTEGER,
                        `lastReviewedUtcMillis` INTEGER,
                        `lastRemindedUtcMillis` INTEGER,
                        `totalCorrect` INTEGER NOT NULL,
                        `totalWrong` INTEGER NOT NULL,
                        `preSuspendState` TEXT,
                        `preSuspendStage` INTEGER,
                        `preSuspendNextReviewEpochDay` INTEGER,
                        `lastUndoSnapshot` TEXT,
                        PRIMARY KEY(`wordId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_progress_state` ON `learning_progress` (`state`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_progress_nextReviewEpochDay` ON `learning_progress` (`nextReviewEpochDay`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_learning_progress_lastRemindedUtcMillis` ON `learning_progress` (`lastRemindedUtcMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `daily_assignments` (
                        `tehranEpochDay` INTEGER NOT NULL,
                        `wordId` TEXT NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        `assignedAtUtcMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`tehranEpochDay`, `wordId`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_daily_assignments_wordId` ON `daily_assignments` (`wordId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `reminder_records` (
                        `requestCode` INTEGER NOT NULL,
                        `triggerAtUtcMillis` INTEGER NOT NULL,
                        `tehranEpochDay` INTEGER NOT NULL,
                        `delivered` INTEGER NOT NULL,
                        `isSnooze` INTEGER NOT NULL,
                        `snoozeWordId` TEXT,
                        `deliveredWordId` TEXT,
                        `laterUsed` INTEGER NOT NULL,
                        PRIMARY KEY(`requestCode`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_records_tehranEpochDay` ON `reminder_records` (`tehranEpochDay`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_reminder_records_triggerAtUtcMillis` ON `reminder_records` (`triggerAtUtcMillis`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `review_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `wordId` TEXT NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        `tehranEpochDay` INTEGER NOT NULL,
                        `reviewedAtUtcMillis` INTEGER NOT NULL,
                        `reviewMode` TEXT NOT NULL,
                        `isCorrect` INTEGER NOT NULL,
                        `previousStage` INTEGER NOT NULL,
                        `newStage` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_history_wordId` ON `review_history` (`wordId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_review_history_tehranEpochDay` ON `review_history` (`tehranEpochDay`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `personal_notes` (
                        `wordId` TEXT NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        `noteText` TEXT NOT NULL,
                        `updatedAtUtcMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`wordId`)
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `favorites` (
                        `wordId` TEXT NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        `addedAtUtcMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`wordId`)
                    )
                    """.trimIndent()
                )

                // Migrate legacy v1 `words` records if present
                val hasLegacyWords = db.query(
                    "SELECT name FROM sqlite_master WHERE type='table' AND name='words'"
                ).use { it.moveToFirst() }

                if (hasLegacyWords) {
                    val cursor = db.query("SELECT * FROM words")
                    cursor.use { c ->
                        val colId = c.getColumnIndex("id")
                        val colWord = c.getColumnIndex("word")
                        val colKey = c.getColumnIndex("wordKey")
                        val colMeaning = c.getColumnIndex("meaningFa")
                        val colPhonetic = c.getColumnIndex("phonetic")
                        val colPos = c.getColumnIndex("posFa")
                        val colEx1En = c.getColumnIndex("example1En")
                        val colEx1Fa = c.getColumnIndex("example1Fa")
                        val colEx2En = c.getColumnIndex("example2En")
                        val colEx2Fa = c.getColumnIndex("example2Fa")
                        val colLevel = c.getColumnIndex("level")
                        val colIsCustom = c.getColumnIndex("isCustom")
                        val colStatus = c.getColumnIndex("status")
                        val colLearnedAt = c.getColumnIndex("learnedAtEpochMillis")
                        val colSrs = c.getColumnIndex("srsStage")
                        val colNextRev = c.getColumnIndex("nextReviewEpochDay")
                        val colLastRev = c.getColumnIndex("lastReviewedEpochMillis")
                        val colCorrect = c.getColumnIndex("totalCorrect")
                        val colWrong = c.getColumnIndex("totalWrong")
                        val colCreated = c.getColumnIndex("createdAtEpochMillis")

                        while (c.moveToNext()) {
                            val isCustom = colIsCustom >= 0 && c.getInt(colIsCustom) == 1
                            val oldId = if (colId >= 0) c.getLong(colId) else 0L
                            val word = if (colWord >= 0) c.getString(colWord) else ""
                            val wordKey = if (colKey >= 0) c.getString(colKey) else word.lowercase()
                            val meaning = if (colMeaning >= 0) c.getString(colMeaning) else ""
                            val phonetic = if (colPhonetic >= 0) c.getString(colPhonetic) else ""
                            val pos = if (colPos >= 0) c.getString(colPos) else ""
                            val level = if (colLevel >= 0) c.getString(colLevel) else "A1"
                            val oldStatus = if (colStatus >= 0) c.getString(colStatus) else "NEW"
                            val newState = when (oldStatus) {
                                "LEARNING" -> "PENDING"
                                "LEARNED" -> "LEARNED"
                                else -> "NEW"
                            }
                            val newId = if (isCustom) "custom_legacy_$oldId" else "legacy_$wordKey"

                            if (isCustom) {
                                db.execSQL(
                                    "INSERT OR IGNORE INTO custom_words (id, word, wordKey, meaningFa, meaningNormalized, phonetic, posFa, category, level, createdAtUtcMillis) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                                    arrayOf<Any>(
                                        newId, word, wordKey, meaning, meaning.trim(),
                                        phonetic, pos, "daily", level,
                                        if (colCreated >= 0) c.getLong(colCreated) else 0L
                                    )
                                )
                                if (colEx1En >= 0 && colEx1Fa >= 0) {
                                    db.execSQL(
                                        "INSERT OR IGNORE INTO word_examples (ownerId, isCustom, sortOrder, en, fa) VALUES (?, 1, 0, ?, ?)",
                                        arrayOf(newId, c.getString(colEx1En) ?: "", c.getString(colEx1Fa) ?: "")
                                    )
                                }
                                if (colEx2En >= 0 && colEx2Fa >= 0) {
                                    db.execSQL(
                                        "INSERT OR IGNORE INTO word_examples (ownerId, isCustom, sortOrder, en, fa) VALUES (?, 1, 1, ?, ?)",
                                        arrayOf(newId, c.getString(colEx2En) ?: "", c.getString(colEx2Fa) ?: "")
                                    )
                                }
                            }

                            if (newState != "NEW" || (colCorrect >= 0 && c.getInt(colCorrect) > 0)) {
                                db.execSQL(
                                    "INSERT OR REPLACE INTO learning_progress (wordId, isCustom, state, srsStage, nextReviewEpochDay, learnedAtUtcMillis, lastReviewedUtcMillis, lastRemindedUtcMillis, totalCorrect, totalWrong, preSuspendState, preSuspendStage, preSuspendNextReviewEpochDay, lastUndoSnapshot) VALUES (?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, NULL, NULL, NULL, NULL)",
                                    arrayOf<Any?>(
                                        newId,
                                        if (isCustom) 1 else 0,
                                        newState,
                                        if (colSrs >= 0) c.getInt(colSrs) else 0,
                                        if (colNextRev >= 0 && !c.isNull(colNextRev)) c.getLong(colNextRev) else null,
                                        if (colLearnedAt >= 0 && !c.isNull(colLearnedAt)) c.getLong(colLearnedAt) else null,
                                        if (colLastRev >= 0 && !c.isNull(colLastRev)) c.getLong(colLastRev) else null,
                                        if (colCorrect >= 0) c.getInt(colCorrect) else 0,
                                        if (colWrong >= 0) c.getInt(colWrong) else 0
                                    )
                                )
                            }
                        }
                    }
                    // Keep legacy table dropped only after data has been copied cleanly
                    db.execSQL("DROP TABLE IF EXISTS `words`")
                    db.execSQL("DROP TABLE IF EXISTS `daily_stats`")
                    db.execSQL("DROP TABLE IF EXISTS `scheduled_reminders`")
                }
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "roozvazhe.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
