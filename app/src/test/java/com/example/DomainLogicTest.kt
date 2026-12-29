package com.example

import com.example.data.repository.VocabularyRepository
import com.example.domain.LearningState
import com.example.domain.LearningStateMachine
import com.example.domain.LearningStateRecord
import com.example.domain.PersianSearchNormalizer
import com.example.domain.PlacementTestEngine
import com.example.domain.PlacementVocabItem
import com.example.domain.TehranJalaliCalendar
import com.example.domain.UndoSnapshot
import com.example.domain.toPersianDigits
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import kotlin.random.Random

class DomainLogicTest {

    @Test
    fun persianNormalizer_unifiesArabicLettersDiacriticsAndHalfSpace() {
        val arabic = "كِتاب‌خانه ي عَرَبي"
        val persian = "کتاب خانه ی عربی"
        assertEquals(PersianSearchNormalizer.normalize(persian), PersianSearchNormalizer.normalize(arabic))
        assertTrue(PersianSearchNormalizer.matches("کتاب", "كِتاب"))
        assertTrue(PersianSearchNormalizer.matches("مدرسه", "مَدْرَسَة"))
        assertEquals("hello world", PersianSearchNormalizer.normalizeEnglishSpelling("  Hello   WORLD "))
    }

    @Test
    fun jalaliCalendar_convertsKnownDateAndFormatsPersianDigits() {
        // 2025-03-21 == 1404/01/01 (Nowruz)
        val jalali = TehranJalaliCalendar.gregorianToJalali(2025, 3, 21)
        assertEquals(1404, jalali.year)
        assertEquals(1, jalali.month)
        assertEquals(1, jalali.day)
        assertEquals("۱۴۰۴/۰۱/۰۱", jalali.formatNumericFa())
        assertEquals("۱۲۳۴۵۶۷۸۹۰", "1234567890".toPersianDigits())
    }

    @Test
    fun tehranEpochDay_isIndependentOfDeviceTimezone() {
        val instant = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2025, Calendar.MARCH, 21, 21, 0, 0) // 00:30 next day in Tehran (+3:30)
        }.timeInMillis
        val originalTz = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))
            val dayFromLa = TehranJalaliCalendar.tehranEpochDay(instant)
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo"))
            val dayFromTokyo = TehranJalaliCalendar.tehranEpochDay(instant)
            assertEquals(dayFromLa, dayFromTokyo)
            assertEquals(TehranJalaliCalendar.JalaliDate(1404, 1, 2), TehranJalaliCalendar.jalaliFromTehranEpochDay(dayFromLa))
        } finally {
            TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun dailyCap_respectsPendingLimitOf15() {
        assertEquals(5, LearningStateMachine.computeNewWordsToAssign(5, 0))
        assertEquals(5, LearningStateMachine.computeNewWordsToAssign(5, 10))
        assertEquals(3, LearningStateMachine.computeNewWordsToAssign(5, 12))
        assertEquals(0, LearningStateMachine.computeNewWordsToAssign(5, 15))
        // Wrong answers may temporarily push pending > 15; cap returns 0
        assertEquals(0, LearningStateMachine.computeNewWordsToAssign(10, 17))
    }

    @Test
    fun suspendAndResume_restoresExactStateStageAndReviewDate() {
        val initial = LearningStateRecord(
            wordId = "a1_0001",
            state = LearningState.LEARNED,
            srsStage = 3,
            nextReviewEpochDay = 20_100L
        )
        val suspended = LearningStateMachine.suspendWord(initial).updated
        assertEquals(LearningState.SUSPENDED, suspended.state)
        assertEquals(LearningState.LEARNED, suspended.preSuspendState)
        assertEquals(3, suspended.preSuspendStage)
        assertEquals(20_100L, suspended.preSuspendNextReviewEpochDay)

        val resumed = LearningStateMachine.resumeWord(suspended).updated
        assertEquals(LearningState.LEARNED, resumed.state)
        assertEquals(3, resumed.srsStage)
        assertEquals(20_100L, resumed.nextReviewEpochDay)
        assertNull(resumed.preSuspendState)
    }

    @Test
    fun overdueReview_calculatesNextIntervalFromActualAnswerDate() {
        val overdueWord = LearningStateRecord(
            wordId = "a1_0002",
            state = LearningState.LEARNED,
            srsStage = 1, // next interval stage 2 = 7 days
            nextReviewEpochDay = 20_000L // overdue by 50 days
        )
        val actualAnswerDay = 20_050L
        val outcome = LearningStateMachine.recordReviewAnswer(
            record = overdueWord,
            isCorrect = true,
            nowUtcMillis = 1_000_000L,
            todayTehranEpochDay = actualAnswerDay
        )
        assertEquals(LearningState.LEARNED, outcome.updated.state)
        assertEquals(2, outcome.updated.srsStage)
        assertEquals(actualAnswerDay + 7L, outcome.updated.nextReviewEpochDay)
    }

    @Test
    fun wrongReviewAnswer_returnsWordToPendingAndResetsStage() {
        val learned = LearningStateRecord(
            wordId = "a1_0003",
            state = LearningState.LEARNED,
            srsStage = 3,
            nextReviewEpochDay = 20_050L,
            totalCorrect = 4,
            totalWrong = 1
        )
        val outcome = LearningStateMachine.recordReviewAnswer(learned, false, 2_000L, 20_050L)
        assertEquals(LearningState.PENDING, outcome.updated.state)
        assertEquals(0, outcome.updated.srsStage)
        assertNull(outcome.updated.nextReviewEpochDay)
        assertEquals(4, outcome.updated.totalCorrect)
        assertEquals(2, outcome.updated.totalWrong)
    }

    @Test
    fun undoSnapshot_roundTripsAndRestoresExactRecord() {
        val original = LearningStateRecord(
            wordId = "a1_0004",
            state = LearningState.PENDING,
            srsStage = 0,
            lastRemindedUtcMillis = 555_000L
        )
        val outcome = LearningStateMachine.markLearned(original, 999_000L, 20_050L)
        val encoded = outcome.undoSnapshot.encode()
        val decoded = UndoSnapshot.decode(encoded)
        assertNotNull(decoded)
        val restored = LearningStateMachine.applyUndo(outcome.updated, decoded!!)
        assertEquals(LearningState.PENDING, restored.state)
        assertEquals(0, restored.srsStage)
        assertNull(restored.nextReviewEpochDay)
        assertEquals(555_000L, restored.lastRemindedUtcMillis)
    }

    @Test
    fun globalReminderSlots_enforce45MinSpacingAndReduceWhenWindowTooShort() {
        val baseUtc = Calendar.getInstance(TehranJalaliCalendar.TEHRAN_TZ).apply {
            set(2025, Calendar.MAY, 1, 6, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val normal = LearningStateMachine.computeGlobalReminderSlots(
            baseUtcMillis = baseUtc,
            dayOffset = 0,
            startMinutes = 9 * 60,
            endMinutes = 21 * 60,
            requestedCount = 6,
            random = Random(42)
        )
        assertEquals(6, normal.effectiveCount)
        assertFalse(normal.reducedDueToWindow)
        for (i in 1 until normal.slotTimestampsUtc.size) {
            val diffMinutes = (normal.slotTimestampsUtc[i] - normal.slotTimestampsUtc[i - 1]) / 60_000L
            assertTrue("Expected >= 45m spacing, got $diffMinutes", diffMinutes >= 44L)
        }

        // Narrow 60-minute window can fit at most 2 reminders with 45-min spacing
        val narrow = LearningStateMachine.computeGlobalReminderSlots(
            baseUtcMillis = baseUtc,
            dayOffset = 0,
            startMinutes = 10 * 60,
            endMinutes = 11 * 60,
            requestedCount = 6,
            random = Random(7)
        )
        assertTrue(narrow.reducedDueToWindow)
        assertEquals(2, narrow.effectiveCount)
    }

    @Test
    fun wordSelection_excludesMasteredAndSuspendedAndPrefersOldest() {
        val candidates = listOf(
            LearningStateRecord("m1", LearningState.MASTERED, lastRemindedUtcMillis = null),
            LearningStateRecord("s1", LearningState.SUSPENDED, lastRemindedUtcMillis = null),
            LearningStateRecord("p_recent", LearningState.PENDING, lastRemindedUtcMillis = 1000L),
            LearningStateRecord("p_oldest", LearningState.PENDING, lastRemindedUtcMillis = 100L)
        )
        val picked = LearningStateMachine.selectNextNotificationWord(candidates, Random(1))
        assertEquals("p_oldest", picked?.wordId)
    }

    @Test
    fun laterSnooze_movesOutsideActiveHoursToNextMorning() {
        val lateNight = TehranJalaliCalendar.tehranUtcMillis(
            baseUtcMillis = Calendar.getInstance(TehranJalaliCalendar.TEHRAN_TZ).apply {
                set(2025, Calendar.MAY, 1, 21, 5, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis,
            dayOffset = 0,
            hourOfDay = 21,
            minute = 5
        )
        val snoozed = LearningStateMachine.computeLaterSnoozeUtcMillis(lateNight, 9 * 60, 21 * 60)
        assertEquals(9 * 60, TehranJalaliCalendar.tehranMinuteOfDay(snoozed))
        assertEquals(TehranJalaliCalendar.tehranEpochDay(lateNight) + 1, TehranJalaliCalendar.tehranEpochDay(snoozed))
    }

    @Test
    fun placementTest_balances20QuestionsAndRecommendsLevel() {
        val levels = listOf("A1", "A2", "B1", "B2")
        val items = levels.flatMap { lvl ->
            (1..10).map { i -> PlacementVocabItem("${lvl}_$i", "word_${lvl}_$i", "معنی_${lvl}_$i", lvl) }
        }
        val questions = PlacementTestEngine.buildTest(items, seed = 99L)
        assertEquals(20, questions.size)
        levels.forEach { lvl ->
            assertEquals(5, questions.count { it.target.level == lvl })
        }
        val answers = questions.associate { it.target.id to (it.target.level == "A1" || it.target.level == "A2") }
        val result = PlacementTestEngine.evaluate(answers, questions)
        assertEquals("A2", result.recommendedLevel)
    }

    @Test
    fun streaks_calculateCurrentAndBestCorrectly() {
        val (cur, best) = VocabularyRepository.calculateStreaks(
            activeDays = setOf(100L, 101L, 102L, 105L, 106L),
            todayEpochDay = 106L
        )
        assertEquals(2, cur)
        assertEquals(3, best)
    }
}
