package com.example.domain

import kotlin.random.Random

data class PlacementVocabItem(
    val id: String,
    val word: String,
    val meaningFa: String,
    val level: String
)

data class PlacementQuestion(
    val target: PlacementVocabItem,
    val options: List<PlacementVocabItem>,
    val enToFa: Boolean
)

data class PlacementLevelScore(
    val level: String,
    val correct: Int,
    val total: Int
) {
    val ratio: Float get() = if (total > 0) correct.toFloat() / total else 0f
}

data class PlacementResult(
    val recommendedLevel: String,
    val levelScores: List<PlacementLevelScore>,
    val totalCorrect: Int,
    val totalQuestions: Int,
    val explanationFa: String
)

/**
 * Optional 20-question placement test evenly balanced across A1, A2, B1, and B2.
 * Never mutates learning progress unless the user explicitly confirms the starting level.
 */
object PlacementTestEngine {
    const val TOTAL_QUESTIONS = 20
    const val PER_LEVEL = 5
    private val LEVELS = listOf("A1", "A2", "B1", "B2")

    fun buildTest(allItems: List<PlacementVocabItem>, seed: Long = System.currentTimeMillis()): List<PlacementQuestion> {
        val random = Random(seed)
        val byLevel = LEVELS.associateWith { lvl ->
            allItems.filter { it.level.equals(lvl, ignoreCase = true) }.shuffled(random)
        }
        val questions = mutableListOf<PlacementQuestion>()
        var qIndex = 0
        for (lvl in LEVELS) {
            val pool = byLevel[lvl].orEmpty()
            val selected = pool.take(PER_LEVEL)
            for (target in selected) {
                val distractors = pool
                    .filter { it.id != target.id && it.meaningFa != target.meaningFa }
                    .shuffled(random)
                    .take(3)
                val options = (distractors + target).shuffled(random)
                questions.add(
                    PlacementQuestion(
                        target = target,
                        options = options,
                        enToFa = qIndex % 2 == 0
                    )
                )
                qIndex++
            }
        }
        return questions
    }

    fun evaluate(answers: Map<String, Boolean>, questions: List<PlacementQuestion>): PlacementResult {
        val scores = LEVELS.map { lvl ->
            val qs = questions.filter { it.target.level.equals(lvl, true) }
            val correct = qs.count { answers[it.target.id] == true }
            PlacementLevelScore(lvl, correct, qs.size)
        }
        val scoreMap = scores.associateBy { it.level }
        val recommended = when {
            (scoreMap["B2"]?.ratio ?: 0f) >= 0.8f && (scoreMap["B1"]?.ratio ?: 0f) >= 0.6f -> "B2"
            (scoreMap["B2"]?.ratio ?: 0f) >= 0.6f && (scoreMap["B1"]?.ratio ?: 0f) >= 0.6f -> "B2"
            (scoreMap["B1"]?.ratio ?: 0f) >= 0.6f && (scoreMap["A2"]?.ratio ?: 0f) >= 0.6f -> "B1"
            (scoreMap["A2"]?.ratio ?: 0f) >= 0.6f && (scoreMap["A1"]?.ratio ?: 0f) >= 0.6f -> "A2"
            (scoreMap["A1"]?.ratio ?: 0f) >= 0.8f -> "A2"
            else -> "A1"
        }
        val totalCorrect = answers.values.count { it }
        val explanation = when (recommended) {
            "A1" -> "شروع از سطح مبتدی (A1) کمک می‌کند پایه واژگان روزمره را محکم بسازید."
            "A2" -> "با واژه‌های پایه آشنا هستید؛ شروع از سطح A2 سرعت مناسبی برایتان دارد."
            "B1" -> "دانش خوبی در سطوح ابتدایی دارید؛ سطح متوسط (B1) انتخاب ایده‌آلی است."
            else -> "عملکرد شما در سطوح میانی قوی بود؛ شروع از B2 بیشترین بازده را دارد."
        }
        return PlacementResult(
            recommendedLevel = recommended,
            levelScores = scores,
            totalCorrect = totalCorrect,
            totalQuestions = questions.size,
            explanationFa = explanation + " این نتیجه فقط پیشنهاد است و می‌توانید سطح را دستی تغییر دهید."
        )
    }
}
