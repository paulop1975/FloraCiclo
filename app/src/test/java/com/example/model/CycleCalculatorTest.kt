package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CycleCalculatorTest {

    @Test
    fun simpleDate_epochDay_roundTripIsExact() {
        val date = SimpleDate(2026, 12, 1)
        val epoch = date.toEpochDay()
        val decoded = SimpleDate.fromEpochDay(epoch)
        assertEquals(date, decoded)
    }

    @Test
    fun cycleCalculator_predictsOvulationAndFertileWindow() {
        val profile = WomanProfile(
            id = "p1",
            userId = "u1",
            name = "Sofia",
            averageCycleLength = 28L,
            averagePeriodLength = 5L,
            lutealPhaseLength = 14L
        )
        val startEpoch = SimpleDate(2026, 11, 10).toEpochDay()
        val cycles = listOf(
            CycleEntry(
                id = "c1",
                userId = "u1",
                profileId = "p1",
                startDateEpochDay = startEpoch,
                endDateEpochDay = startEpoch + 4
            )
        )

        val todayOvulation = startEpoch + 14 // Day 15 (28 - 14 = 14 days from start)
        val overview = CycleCalculator.computeOverview(profile, cycles, todayEpochDay = todayOvulation)

        assertEquals(CyclePhase.OVULATION, overview.currentPhase)
        assertEquals(todayOvulation, overview.ovulationEpochDay)
        assertTrue(overview.isInFertileWindowToday)
        assertEquals(startEpoch + 28, overview.nextPeriodStartEpochDay)

        val day1Eval = CycleCalculator.evaluateDay(profile, cycles, startEpoch)
        assertEquals(CyclePhase.MENSTRUATION, day1Eval.phase)
    }
}
