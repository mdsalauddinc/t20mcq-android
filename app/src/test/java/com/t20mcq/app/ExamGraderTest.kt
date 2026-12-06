package com.t20mcq.app

import com.t20mcq.app.util.ExamGrader
import org.junit.Assert.assertEquals
import org.junit.Test

class ExamGraderTest {
    @Test
    fun gradesNegativeMarkingAccurately() {
        val correct = mapOf(1 to "1", 2 to "2", 3 to "3", 4 to "4")
        val selected = mapOf(1 to "1", 2 to "1", 3 to "3") // 2 right, 1 wrong, 1 skipped
        val res = ExamGrader.grade(correct, selected, negativeMarksPct = 25)
        assertEquals(2, res.correct)
        assertEquals(1, res.wrong)
        assertEquals(1, res.skipped)
        assertEquals(1.75, res.score, 0.001)
        assertEquals(50.0, res.percentage, 0.001)
    }

    @Test
    fun formatsDurationSafely() {
        assertEquals("00:00", ExamGrader.formatDuration(-3))
        assertEquals("10:05", ExamGrader.formatDuration(605))
    }
}
