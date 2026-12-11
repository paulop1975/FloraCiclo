package com.example.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun cycleCalculator_tracksOptionalTpmUntilNextPeriodAndNotDuringMenstruation() {
        val profile = WomanProfile(
            id = "p1",
            userId = "u1",
            name = "Sofia",
            averageCycleLength = 28L,
            averagePeriodLength = 5L,
            lutealPhaseLength = 14L
        )
        val cycle1Start = SimpleDate(2026, 11, 1).toEpochDay()
        val tpmStart = SimpleDate(2026, 11, 23).toEpochDay()
        val cycle2Start = SimpleDate(2026, 11, 29).toEpochDay()

        val cycles = listOf(
            CycleEntry(id = "c1", userId = "u1", profileId = "p1", startDateEpochDay = cycle1Start),
            CycleEntry(id = "c2", userId = "u1", profileId = "p1", startDateEpochDay = cycle2Start)
        )
        val tpmEntries = listOf(
            TpmEntry(id = "t1", userId = "u1", profileId = "p1", startDateEpochDay = tpmStart)
        )

        val tpmDay3Overview = CycleCalculator.computeOverview(
            profile = profile,
            cycles = cycles,
            todayEpochDay = tpmStart + 2,
            tpmEntries = tpmEntries
        )
        assertEquals("t1", tpmDay3Overview.activeTpmEntry?.id)
        assertEquals(3, tpmDay3Overview.activeTpmDayNumber)

        val startDayEval = CycleCalculator.evaluateDay(profile, cycles, tpmStart, tpmEntries)
        assertTrue(startDayEval.isTpmActive)
        assertEquals("t1", startDayEval.loggedTpmEntry?.id)

        val nextPeriodEval = CycleCalculator.evaluateDay(profile, cycles, cycle2Start, tpmEntries)
        assertEquals(CyclePhase.MENSTRUATION, nextPeriodEval.phase)
        assertFalse(nextPeriodEval.isTpmActive)

        val overviewOnPeriod = CycleCalculator.computeOverview(
            profile = profile,
            cycles = cycles,
            todayEpochDay = cycle2Start,
            tpmEntries = tpmEntries
        )
        assertNull(overviewOnPeriod.activeTpmEntry)
        assertNull(overviewOnPeriod.activeTpmDayNumber)
    }
}
