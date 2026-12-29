package com.example.domain

import kotlin.random.Random

/**
 * Primary learning state representation (never a simple boolean).
 */
enum class LearningState(val dbValue: String, val labelFa: String) {
    NEW("NEW", "جدید"),
    PENDING("PENDING", "در صف یادگیری"),
    LEARNED("LEARNED", "یادگرفته‌شده"),
    MASTERED("MASTERED", "مسلط‌شده"),
    SUSPENDED("SUSPENDED", "معلق");

    companion object {
        fun fromDb(value: String): LearningState =
            entries.firstOrNull { it.dbValue == value } ?: NEW
    }
}

data class LearningStateRecord(
    val wordId: String,
    val state: LearningState,
    val srsStage: Int = 0, // 0..4 => intervals 1, 3, 7, 14, 30 days
    val nextReviewEpochDay: Long? = null,
    val learnedAtUtcMillis: Long? = null,
    val lastReviewedUtcMillis: Long? = null,
    val lastRemindedUtcMillis: Long? = null,
    val totalCorrect: Int = 0,
    val totalWrong: Int = 0,
    val preSuspendState: LearningState? = null,
    val preSuspendStage: Int? = null,
    val preSuspendNextReviewEpochDay: Long? = null
)

data class UndoSnapshot(
    val previousState: LearningState,
    val previousSrsStage: Int,
    val previousNextReviewEpochDay: Long?,
    val previousLearnedAtUtcMillis: Long?,
    val previousLastRemindedUtcMillis: Long?,
    val previousPreSuspendState: LearningState?,
    val previousPreSuspendStage: Int?,
    val previousPreSuspendNextReviewEpochDay: Long?,
    val reminderEligible: Boolean
) {
    fun encode(): String = listOf(
        previousState.dbValue,
        previousSrsStage.toString(),
        previousNextReviewEpochDay?.toString().orEmpty(),
        previousLearnedAtUtcMillis?.toString().orEmpty(),
        previousLastRemindedUtcMillis?.toString().orEmpty(),
        previousPreSuspendState?.dbValue.orEmpty(),
        previousPreSuspendStage?.toString().orEmpty(),
        previousPreSuspendNextReviewEpochDay?.toString().orEmpty(),
        if (reminderEligible) "1" else "0"
    ).joinToString("|")

    companion object {
        fun decode(raw: String?): UndoSnapshot? {
            if (raw.isNullOrBlank()) return null
            val parts = raw.split("|")
            if (parts.size < 9) return null
            return UndoSnapshot(
                previousState = LearningState.fromDb(parts[0]),
                previousSrsStage = parts[1].toIntOrNull() ?: 0,
                previousNextReviewEpochDay = parts[2].toLongOrNull(),
                previousLearnedAtUtcMillis = parts[3].toLongOrNull(),
                previousLastRemindedUtcMillis = parts[4].toLongOrNull(),
                previousPreSuspendState = parts[5].takeIf { it.isNotBlank() }?.let(LearningState::fromDb),
                previousPreSuspendStage = parts[6].toIntOrNull(),
                previousPreSuspendNextReviewEpochDay = parts[7].toLongOrNull(),
                reminderEligible = parts[8] == "1"
            )
        }
    }
}

data class TransitionOutcome(
    val updated: LearningStateRecord,
    val undoSnapshot: UndoSnapshot,
    val cancelRemindersForWord: Boolean,
    val scheduleRemindersCheck: Boolean
)

data class ReminderSchedulePlan(
    val slotTimestampsUtc: List<Long>,
    val requestedCount: Int,
    val effectiveCount: Int,
    val reducedDueToWindow: Boolean
)

/**
 * Pure business-logic engine for learning state transitions, spaced repetition,
 * daily assignment cap, reminder slot scheduling, and reminder word selection.
 */
object LearningStateMachine {
    // 1, 3, 7, 14, and 30 days
    val SPACED_INTERVALS_DAYS = intArrayOf(1, 3, 7, 14, 30)
    const val MAX_PENDING_WORDS = 15
    const val MIN_REMINDER_SPACING_MINUTES = 45
    const val LATER_SNOOZE_MINUTES = 30

    /**
     * Exact clarified rule:
     * New words today = min(dailyTarget, max(0, 15 - pendingCount))
     * SUSPENDED and MASTERED words are excluded from pendingCount.
     */
    fun computeNewWordsToAssign(dailyTarget: Int, currentActivePendingCount: Int): Int {
        val safeTarget = dailyTarget.coerceIn(1, 20)
        val capacity = (MAX_PENDING_WORDS - currentActivePendingCount).coerceAtLeast(0)
        return minOf(safeTarget, capacity)
    }

    fun isReminderEligible(state: LearningState): Boolean = state == LearningState.PENDING

    fun createUndoSnapshot(record: LearningStateRecord): UndoSnapshot = UndoSnapshot(
        previousState = record.state,
        previousSrsStage = record.srsStage,
        previousNextReviewEpochDay = record.nextReviewEpochDay,
        previousLearnedAtUtcMillis = record.learnedAtUtcMillis,
        previousLastRemindedUtcMillis = record.lastRemindedUtcMillis,
        previousPreSuspendState = record.preSuspendState,
        previousPreSuspendStage = record.preSuspendStage,
        previousPreSuspendNextReviewEpochDay = record.preSuspendNextReviewEpochDay,
        reminderEligible = isReminderEligible(record.state)
    )

    fun assignToPending(record: LearningStateRecord): TransitionOutcome {
        val snap = createUndoSnapshot(record)
        return TransitionOutcome(
            updated = record.copy(state = LearningState.PENDING),
            undoSnapshot = snap,
            cancelRemindersForWord = false,
            scheduleRemindersCheck = true
        )
    }

    /**
     * User taps "Learned": stops learning reminders, schedules first review in 1 day.
     */
    fun markLearned(
        record: LearningStateRecord,
        nowUtcMillis: Long,
        todayTehranEpochDay: Long
    ): TransitionOutcome {
        val snap = createUndoSnapshot(record)
        return TransitionOutcome(
            updated = record.copy(
                state = LearningState.LEARNED,
                srsStage = 0,
                nextReviewEpochDay = todayTehranEpochDay + SPACED_INTERVALS_DAYS[0],
                learnedAtUtcMillis = nowUtcMillis,
                preSuspendState = null,
                preSuspendStage = null,
                preSuspendNextReviewEpochDay = null
            ),
            undoSnapshot = snap,
            cancelRemindersForWord = true,
            scheduleRemindersCheck = true
        )
    }

    /**
     * "I already know this word": moves directly to MASTERED bypassing review cycle.
     */
    fun markAlreadyKnown(
        record: LearningStateRecord,
        nowUtcMillis: Long
    ): TransitionOutcome {
        val snap = createUndoSnapshot(record)
        return TransitionOutcome(
            updated = record.copy(
                state = LearningState.MASTERED,
                srsStage = SPACED_INTERVALS_DAYS.size,
                nextReviewEpochDay = null,
                learnedAtUtcMillis = record.learnedAtUtcMillis ?: nowUtcMillis,
                preSuspendState = null,
                preSuspendStage = null,
                preSuspendNextReviewEpochDay = null
            ),
            undoSnapshot = snap,
            cancelRemindersForWord = true,
            scheduleRemindersCheck = true
        )
    }

    /**
     * Suspend word while preserving exact prior state, stage, and scheduled review date.
     */
    fun suspendWord(record: LearningStateRecord): TransitionOutcome {
        val snap = createUndoSnapshot(record)
        if (record.state == LearningState.SUSPENDED) {
            return TransitionOutcome(record, snap, cancelRemindersForWord = true, scheduleRemindersCheck = false)
        }
        return TransitionOutcome(
            updated = record.copy(
                state = LearningState.SUSPENDED,
                preSuspendState = record.state,
                preSuspendStage = record.srsStage,
                preSuspendNextReviewEpochDay = record.nextReviewEpochDay
            ),
            undoSnapshot = snap,
            cancelRemindersForWord = true,
            scheduleRemindersCheck = true
        )
    }

    /**
     * Clarified rule: Resuming a suspended word restores its exact previous state and stage.
     */
    fun resumeWord(record: LearningStateRecord): TransitionOutcome {
        val snap = createUndoSnapshot(record)
        if (record.state != LearningState.SUSPENDED) {
            return TransitionOutcome(record, snap, cancelRemindersForWord = false, scheduleRemindersCheck = false)
        }
        val restoredState = record.preSuspendState ?: LearningState.PENDING
        val restoredStage = record.preSuspendStage ?: 0
        val restoredNextReview = record.preSuspendNextReviewEpochDay
        return TransitionOutcome(
            updated = record.copy(
                state = restoredState,
                srsStage = restoredStage,
                nextReviewEpochDay = restoredNextReview,
                preSuspendState = null,
                preSuspendStage = null,
                preSuspendNextReviewEpochDay = null
            ),
            undoSnapshot = snap,
            cancelRemindersForWord = !isReminderEligible(restoredState),
            scheduleRemindersCheck = isReminderEligible(restoredState)
        )
    }

    /**
     * Spaced repetition answer transition.
     * Clarified rule: For an overdue review, next interval is calculated from todayTehranEpochDay
     * (the date it was actually answered), NOT from the old overdue scheduled date.
     */
    fun recordReviewAnswer(
        record: LearningStateRecord,
        isCorrect: Boolean,
        nowUtcMillis: Long,
        todayTehranEpochDay: Long
    ): TransitionOutcome {
        val snap = createUndoSnapshot(record)
        return if (isCorrect) {
            val nextStage = record.srsStage + 1
            if (nextStage >= SPACED_INTERVALS_DAYS.size) {
                // Completed final 30-day review stage -> MASTERED
                TransitionOutcome(
                    updated = record.copy(
                        state = LearningState.MASTERED,
                        srsStage = SPACED_INTERVALS_DAYS.size,
                        nextReviewEpochDay = null,
                        lastReviewedUtcMillis = nowUtcMillis,
                        totalCorrect = record.totalCorrect + 1
                    ),
                    undoSnapshot = snap,
                    cancelRemindersForWord = true,
                    scheduleRemindersCheck = false
                )
            } else {
                val intervalDays = SPACED_INTERVALS_DAYS[nextStage]
                TransitionOutcome(
                    updated = record.copy(
                        state = LearningState.LEARNED,
                        srsStage = nextStage,
                        nextReviewEpochDay = todayTehranEpochDay + intervalDays,
                        lastReviewedUtcMillis = nowUtcMillis,
                        totalCorrect = record.totalCorrect + 1
                    ),
                    undoSnapshot = snap,
                    cancelRemindersForWord = true,
                    scheduleRemindersCheck = false
                )
            }
        } else {
            // Wrong answer returns to PENDING (may temporarily exceed 15) and resets stage
            TransitionOutcome(
                updated = record.copy(
                    state = LearningState.PENDING,
                    srsStage = 0,
                    nextReviewEpochDay = null,
                    lastReviewedUtcMillis = nowUtcMillis,
                    totalWrong = record.totalWrong + 1
                ),
                undoSnapshot = snap,
                cancelRemindersForWord = false,
                scheduleRemindersCheck = true
            )
        }
    }

    /**
     * Full Undo restoration: restores exact previous state, stage, review date, and reminder eligibility.
     */
    fun applyUndo(current: LearningStateRecord, snapshot: UndoSnapshot): LearningStateRecord {
        return current.copy(
            state = snapshot.previousState,
            srsStage = snapshot.previousSrsStage,
            nextReviewEpochDay = snapshot.previousNextReviewEpochDay,
            learnedAtUtcMillis = snapshot.previousLearnedAtUtcMillis,
            lastRemindedUtcMillis = snapshot.previousLastRemindedUtcMillis,
            preSuspendState = snapshot.previousPreSuspendState,
            preSuspendStage = snapshot.previousPreSuspendStage,
            preSuspendNextReviewEpochDay = snapshot.previousPreSuspendNextReviewEpochDay
        )
    }

    /**
     * Word selection algorithm at notification delivery time:
     * 1. Strictly only PENDING words (excludes NEW, LEARNED, MASTERED, SUSPENDED).
     * 2. Prefer word with longest time since last reminder (null/0 first).
     * 3. Randomly pick among equally eligible oldest-reminded words.
     */
    fun selectNextNotificationWord(
        candidates: List<LearningStateRecord>,
        random: Random = Random.Default
    ): LearningStateRecord? {
        val eligible = candidates.filter { it.state == LearningState.PENDING }
        if (eligible.isEmpty()) return null
        val oldestTs = eligible.minOf { it.lastRemindedUtcMillis ?: 0L }
        val tied = eligible.filter { (it.lastRemindedUtcMillis ?: 0L) == oldestTs }
        return tied[random.nextInt(tied.size)]
    }

    /**
     * Generates global daily notification timestamps inside Asia/Tehran active hours
     * enforcing at least 45 minutes between any two notifications.
     * Reduces count cleanly if requested count cannot fit in the active window.
     */
    fun computeGlobalReminderSlots(
        baseUtcMillis: Long,
        dayOffset: Int,
        startMinutes: Int,
        endMinutes: Int,
        requestedCount: Int,
        minFutureUtcMillis: Long = baseUtcMillis + 60_000L,
        random: Random = Random.Default
    ): ReminderSchedulePlan {
        val safeStart = startMinutes.coerceIn(0, 23 * 60)
        val safeEnd = endMinutes.coerceIn(safeStart, 23 * 60 + 59)
        val windowMinutes = (safeEnd - safeStart).coerceAtLeast(0)
        val maxFit = if (windowMinutes < 1) {
            0
        } else {
            1 + (windowMinutes / MIN_REMINDER_SPACING_MINUTES)
        }
        val effectiveCount = requestedCount.coerceAtLeast(0).coerceAtMost(maxFit)
        val reduced = effectiveCount < requestedCount

        if (effectiveCount == 0) {
            return ReminderSchedulePlan(emptyList(), requestedCount, 0, reduced)
        }

        val slotMinutes = mutableListOf<Int>()
        if (effectiveCount == 1) {
            val mid = (safeStart + safeEnd) / 2
            val jitter = if (windowMinutes >= 20) random.nextInt(-8, 9) else 0
            slotMinutes.add((mid + jitter).coerceIn(safeStart, safeEnd))
        } else {
            val totalSpacing = windowMinutes.toDouble() / (effectiveCount - 1)
            val slack = ((totalSpacing - MIN_REMINDER_SPACING_MINUTES) / 2.0).coerceAtLeast(0.0)
            val maxJitter = slack.toInt().coerceAtMost(12)
            for (i in 0 until effectiveCount) {
                val baseMinute = (safeStart + totalSpacing * i).toInt()
                val jitter = if (maxJitter > 0) random.nextInt(-maxJitter, maxJitter + 1) else 0
                val minAllowed = if (i == 0) safeStart else slotMinutes[i - 1] + MIN_REMINDER_SPACING_MINUTES
                val remainingNeeded = (effectiveCount - 1 - i) * MIN_REMINDER_SPACING_MINUTES
                val maxAllowed = (safeEnd - remainingNeeded).coerceAtLeast(minAllowed)
                val chosen = (baseMinute + jitter).coerceIn(minAllowed, maxAllowed)
                slotMinutes.add(chosen.coerceIn(safeStart, safeEnd))
            }
        }

        val timestamps = slotMinutes.map { minuteOfDay ->
            TehranJalaliCalendar.tehranUtcMillis(
                baseUtcMillis = baseUtcMillis,
                dayOffset = dayOffset,
                hourOfDay = minuteOfDay / 60,
                minute = minuteOfDay % 60,
                second = random.nextInt(0, 40)
            )
        }.filter { it >= minFutureUtcMillis }

        return ReminderSchedulePlan(
            slotTimestampsUtc = timestamps,
            requestedCount = requestedCount,
            effectiveCount = effectiveCount,
            reducedDueToWindow = reduced
        )
    }

    /**
     * Computes the "Later" snooze timestamp (30 min from now; if outside active hours,
     * moves to the beginning of the next active period in Asia/Tehran).
     * Clarified rule: exempt from 45-min spacing and global daily limit; allowed once per chain.
     */
    fun computeLaterSnoozeUtcMillis(
        nowUtcMillis: Long,
        startMinutes: Int,
        endMinutes: Int
    ): Long {
        val candidate = nowUtcMillis + LATER_SNOOZE_MINUTES * 60_000L
        val candidateMinOfDay = TehranJalaliCalendar.tehranMinuteOfDay(candidate)
        return when {
            candidateMinOfDay in startMinutes..endMinutes -> candidate
            candidateMinOfDay < startMinutes -> TehranJalaliCalendar.tehranUtcMillis(
                candidate, dayOffset = 0, hourOfDay = startMinutes / 60, minute = startMinutes % 60
            )
            else -> TehranJalaliCalendar.tehranUtcMillis(
                candidate, dayOffset = 1, hourOfDay = startMinutes / 60, minute = startMinutes % 60
            )
        }
    }

    fun stageLabelFa(srsStage: Int, state: LearningState): String = when {
        state == LearningState.NEW -> "جدید"
        state == LearningState.PENDING -> "در صف یادگیری"
        state == LearningState.SUSPENDED -> "معلق"
        state == LearningState.MASTERED -> "مسلط‌شده"
        srsStage <= 0 -> "روز ۱"
        srsStage == 1 -> "روز ۳"
        srsStage == 2 -> "روز ۷"
        srsStage == 3 -> "روز ۱۴"
        srsStage == 4 -> "روز ۳۰"
        else -> "مسلط‌شده"
    }
}
