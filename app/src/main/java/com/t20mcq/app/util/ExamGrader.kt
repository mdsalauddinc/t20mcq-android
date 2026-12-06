package com.t20mcq.app.util

import androidx.core.text.HtmlCompat
import kotlin.math.round

object HtmlHelper {
    fun toPlainText(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_COMPACT)
            .toString()
            .replace("\uFFFC", "")
            .trim()
    }

    fun hasRichHtml(raw: String?): Boolean {
        if (raw.isNullOrBlank()) return false
        return raw.contains("<table", ignoreCase = true) ||
            raw.contains("<img", ignoreCase = true) ||
            raw.contains("<svg", ignoreCase = true) ||
            raw.contains("<ul", ignoreCase = true) ||
            raw.contains("<ol", ignoreCase = true)
    }
}

data class LocalGradeResult(
    val totalQuestions: Int,
    val answered: Int,
    val correct: Int,
    val wrong: Int,
    val skipped: Int,
    val score: Double,
    val percentage: Double,
    val feedbackMessage: String
)

/**
 * Pure Kotlin grading engine matching t20mcq.com's exact scoring math:
 * score = correct - (wrong * negativeMarksPct / 100.0)
 */
object ExamGrader {
    fun grade(
        correctAnswersById: Map<Int, String?>,
        selectedAnswersById: Map<Int, String>,
        negativeMarksPct: Int = 0
    ): LocalGradeResult {
        val total = correctAnswersById.size
        var correct = 0
        var wrong = 0

        for ((qid, selected) in selectedAnswersById) {
            if (!correctAnswersById.containsKey(qid)) continue
            val expected = correctAnswersById[qid]?.trim()
            if (expected != null && expected == selected.trim()) {
                correct++
            } else {
                wrong++
            }
        }

        val answered = correct + wrong
        val skipped = (total - answered).coerceAtLeast(0)
        val rawScore = correct - (wrong * negativeMarksPct / 100.0)
        val score = round(rawScore * 100.0) / 100.0
        val pct = if (total > 0) round((correct.toDouble() / total) * 10000.0) / 100.0 else 0.0

        val feedback = when {
            pct >= 80.0 -> "Outstanding Achievement! Keep up the great work!"
            pct >= 60.0 -> "Well Done! You're making excellent progress!"
            pct >= 40.0 -> "Good effort! With more practice, you'll excel!"
            else -> "Don't give up! Every attempt brings you closer to success!"
        }

        return LocalGradeResult(
            totalQuestions = total,
            answered = answered,
            correct = correct,
            wrong = wrong,
            skipped = skipped,
            score = score,
            percentage = pct,
            feedbackMessage = feedback
        )
    }

    fun formatDuration(totalSeconds: Int): String {
        val safe = totalSeconds.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return "%02d:%02d".format(mins, secs)
    }
}
