package com.example.firsttest

import com.example.firsttest.data.Habit
import com.example.firsttest.data.HabitWithDays
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitStreakTest {
    private fun streak(vararg days: Long) = HabitWithDays(Habit(1, "Зарядка"), days.toSet()).streak(today = 100)

    @Test
    fun countsDaysInARow() {
        assertEquals(0, streak())
        assertEquals(1, streak(100))
        assertEquals(3, streak(98, 99, 100))
    }

    @Test
    fun todayMayBeNotDoneYet() = assertEquals(2, streak(98, 99))

    @Test
    fun missedDayBreaksStreak() {
        assertEquals(0, streak(97, 98))
        assertEquals(1, streak(97, 98, 100))
    }
}
