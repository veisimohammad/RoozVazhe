package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WordDao {
    // Bundled words
    @Query("SELECT * FROM bundled_words")
    fun observeBundledWords(): Flow<List<BundledWordEntity>>

    @Query("SELECT * FROM bundled_words")
    suspend fun getAllBundledWords(): List<BundledWordEntity>

    @Query("SELECT * FROM bundled_words WHERE id = :id LIMIT 1")
    suspend fun getBundledWordById(id: String): BundledWordEntity?

    @Query("SELECT * FROM bundled_words WHERE wordKey = :wordKey LIMIT 1")
    suspend fun getBundledWordByKey(wordKey: String): BundledWordEntity?

    @Query("SELECT COUNT(*) FROM bundled_words")
    suspend fun getBundledWordCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBundledWords(words: List<BundledWordEntity>)

    // Custom words
    @Query("SELECT * FROM custom_words ORDER BY createdAtUtcMillis DESC")
    fun observeCustomWords(): Flow<List<CustomWordEntity>>

    @Query("SELECT * FROM custom_words")
    suspend fun getAllCustomWords(): List<CustomWordEntity>

    @Query("SELECT * FROM custom_words WHERE id = :id LIMIT 1")
    suspend fun getCustomWordById(id: String): CustomWordEntity?

    @Query("SELECT * FROM custom_words WHERE wordKey = :wordKey LIMIT 1")
    suspend fun getCustomWordByKey(wordKey: String): CustomWordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomWord(word: CustomWordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomWords(words: List<CustomWordEntity>)

    @Query("DELETE FROM custom_words WHERE id = :id")
    suspend fun deleteCustomWordById(id: String)

    @Query("DELETE FROM custom_words")
    suspend fun clearCustomWords()

    // Examples
    @Query("SELECT * FROM word_examples ORDER BY ownerId, sortOrder ASC")
    fun observeAllExamples(): Flow<List<ExampleEntity>>

    @Query("SELECT * FROM word_examples WHERE ownerId = :ownerId ORDER BY sortOrder ASC")
    suspend fun getExamplesForWord(ownerId: String): List<ExampleEntity>

    @Query("SELECT * FROM word_examples WHERE isCustom = 1")
    suspend fun getAllCustomExamples(): List<ExampleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamples(examples: List<ExampleEntity>)

    @Query("DELETE FROM word_examples WHERE ownerId = :ownerId")
    suspend fun deleteExamplesForWord(ownerId: String)

    @Query("DELETE FROM word_examples WHERE isCustom = 1")
    suspend fun clearCustomExamples()

    // Learning progress
    @Query("SELECT * FROM learning_progress")
    fun observeAllProgress(): Flow<List<LearningProgressEntity>>

    @Query("SELECT * FROM learning_progress")
    suspend fun getAllProgress(): List<LearningProgressEntity>

    @Query("SELECT * FROM learning_progress WHERE wordId = :wordId LIMIT 1")
    suspend fun getProgress(wordId: String): LearningProgressEntity?

    @Query("SELECT * FROM learning_progress WHERE state = 'PENDING'")
    suspend fun getPendingProgress(): List<LearningProgressEntity>

    @Query("SELECT COUNT(*) FROM learning_progress WHERE state = 'PENDING'")
    suspend fun getPendingCount(): Int

    @Query("SELECT COUNT(*) FROM learning_progress WHERE state = 'LEARNED' AND nextReviewEpochDay IS NOT NULL AND nextReviewEpochDay <= :todayEpochDay")
    suspend fun getDueReviewCount(todayEpochDay: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(progress: LearningProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgressList(list: List<LearningProgressEntity>)

    @Query("DELETE FROM learning_progress WHERE wordId = :wordId")
    suspend fun deleteProgressByWordId(wordId: String)

    @Query("DELETE FROM learning_progress")
    suspend fun clearAllProgress()

    // Daily assignments
    @Query("SELECT * FROM daily_assignments WHERE tehranEpochDay = :epochDay")
    suspend fun getAssignmentsForDay(epochDay: Long): List<DailyAssignmentEntity>

    @Query("SELECT * FROM daily_assignments")
    suspend fun getAllAssignments(): List<DailyAssignmentEntity>

    @Query("SELECT * FROM daily_assignments")
    fun observeAllAssignments(): Flow<List<DailyAssignmentEntity>>

    @Query("SELECT COUNT(*) FROM daily_assignments WHERE tehranEpochDay = :epochDay")
    suspend fun getAssignmentCountForDay(epochDay: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAssignments(assignments: List<DailyAssignmentEntity>)

    @Query("DELETE FROM daily_assignments WHERE wordId = :wordId")
    suspend fun deleteAssignmentsForWord(wordId: String)

    @Query("DELETE FROM daily_assignments")
    suspend fun clearAllAssignments()

    // Reminder records
    @Query("SELECT * FROM reminder_records ORDER BY triggerAtUtcMillis ASC")
    fun observeAllReminderRecords(): Flow<List<ReminderRecordEntity>>

    @Query("SELECT * FROM reminder_records WHERE tehranEpochDay = :epochDay ORDER BY triggerAtUtcMillis ASC")
    suspend fun getReminderRecordsForDay(epochDay: Long): List<ReminderRecordEntity>

    @Query("SELECT * FROM reminder_records WHERE delivered = 0 AND triggerAtUtcMillis >= :minUtcMillis ORDER BY triggerAtUtcMillis ASC")
    suspend fun getUpcomingReminders(minUtcMillis: Long): List<ReminderRecordEntity>

    @Query("SELECT * FROM reminder_records WHERE delivered = 0 AND isSnooze = 0")
    suspend fun getPendingRegularReminders(): List<ReminderRecordEntity>

    @Query("SELECT * FROM reminder_records")
    suspend fun getAllReminderRecords(): List<ReminderRecordEntity>

    @Query("SELECT * FROM reminder_records WHERE requestCode = :requestCode LIMIT 1")
    suspend fun getReminderByCode(requestCode: Int): ReminderRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminderRecord(record: ReminderRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminderRecords(records: List<ReminderRecordEntity>)

    @Query("UPDATE reminder_records SET delivered = 1, deliveredWordId = :wordId WHERE requestCode = :requestCode")
    suspend fun markReminderDelivered(requestCode: Int, wordId: String)

    @Query("DELETE FROM reminder_records WHERE tehranEpochDay = :epochDay AND delivered = 0 AND isSnooze = 0")
    suspend fun deleteUndeliveredRegularForDay(epochDay: Long)

    @Query("DELETE FROM reminder_records WHERE delivered = 0 AND isSnooze = 1 AND snoozeWordId = :wordId")
    suspend fun deletePendingSnoozeForWord(wordId: String)

    @Query("DELETE FROM reminder_records WHERE requestCode = :requestCode")
    suspend fun deleteReminderByCode(requestCode: Int)

    @Query("DELETE FROM reminder_records")
    suspend fun clearReminderRecords()

    // Review history
    @Query("SELECT * FROM review_history ORDER BY reviewedAtUtcMillis DESC")
    fun observeAllReviewHistory(): Flow<List<ReviewHistoryEntity>>

    @Query("SELECT * FROM review_history ORDER BY reviewedAtUtcMillis DESC")
    suspend fun getAllReviewHistory(): List<ReviewHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReviewHistory(entry: ReviewHistoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReviewHistoryList(entries: List<ReviewHistoryEntity>)

    @Query("DELETE FROM review_history WHERE wordId = :wordId")
    suspend fun deleteReviewHistoryForWord(wordId: String)

    @Query("DELETE FROM review_history")
    suspend fun clearReviewHistory()

    // Personal notes
    @Query("SELECT * FROM personal_notes")
    fun observeAllNotes(): Flow<List<PersonalNoteEntity>>

    @Query("SELECT * FROM personal_notes")
    suspend fun getAllNotes(): List<PersonalNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: PersonalNoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<PersonalNoteEntity>)

    @Query("DELETE FROM personal_notes WHERE wordId = :wordId")
    suspend fun deleteNoteForWord(wordId: String)

    @Query("DELETE FROM personal_notes")
    suspend fun clearNotes()

    // Favorites
    @Query("SELECT * FROM favorites")
    fun observeAllFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites")
    suspend fun getAllFavorites(): List<FavoriteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(favorite: FavoriteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorites(favorites: List<FavoriteEntity>)

    @Query("DELETE FROM favorites WHERE wordId = :wordId")
    suspend fun deleteFavorite(wordId: String)

    @Query("DELETE FROM favorites")
    suspend fun clearFavorites()
}
