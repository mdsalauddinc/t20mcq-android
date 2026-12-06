package com.t20mcq.app

import com.t20mcq.app.util.ExamGrader
import org.junit.Assert.assertEquals
import org.junit.Test

class ExamGraderTest {

    @Test
    fun gradesWithoutNegativeMarksAccurately() {
        val correctMap = mapOf(1 to "1", 2 to "2", 3 to "3", 4 to "4")
        val selected = mapOf(1 to "1", 2 to "3", 3 to "3")

        val res = ExamGrader.grade(correctMap, selected, negativeMarksPct = 0)
        assertEquals(4, res.totalQuestions)
        assertEquals(3, res.answered)
        assertEquals(2, res.correct)
        assertEquals(1, res.wrong)
        assertEquals(1, res.skipped)
        assertEquals(2.0, res.score, 0.001)
        assertEquals(50.0, res.percentage, 0.001)
    }

    @Test
    fun gradesWith25PercentNegativeMarkingAccurately() {
        val correctMap = mapOf(1 to "1", 2 to "2", 3 to "3", 4 to "4", 5 to "1")
        val selected = mapOf(1 to "1", 2 to "1", 3 to "1", 4 to "4") // 2 right, 2 wrong, 1 skipped

        val res = ExamGrader.grade(correctMap, selected, negativeMarksPct = 25)
        assertEquals(2, res.correct)
        assertEquals(2, res.wrong)
        assertEquals(1, res.skipped)
        // 2 - (2 * 0.25) = 1.50
        assertEquals(1.5, res.score, 0.001)
        assertEquals(40.0, res.percentage, 0.001)
    }

    @Test
    fun ignoresUnknownQuestionIdsAndHandlesEmptySelection() {
        val correctMap = mapOf(10 to "2", 20 to "4")
        val selected = mapOf(999 to "1")

        val res = ExamGrader.grade(correctMap, selected, negativeMarksPct = 25)
        assertEquals(0, res.answered)
        assertEquals(0, res.correct)
        assertEquals(0, res.wrong)
        assertEquals(2, res.skipped)
        assertEquals(0.0, res.score, 0.001)
    }

    @Test
    fun formatsCountdownDurationCorrectly() {
        assertEquals("00:00", ExamGrader.formatDuration(0))
        assertEquals("00:00", ExamGrader.formatDuration(-5))
        assertEquals("09:05", ExamGrader.formatDuration(545))
        assertEquals("20:00", ExamGrader.formatDuration(1200))
    }
}
