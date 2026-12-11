package com.example.model

import androidx.annotation.StringRes
import com.example.R
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure Gregorian calendar date utilities compatible with minSdk 24 (no java.time dependency).
 */
data class SimpleDate(val year: Int, val month: Int, val day: Int) {
    fun toEpochDay(): Long {
        var y = year.toLong()
        val m = month.toLong()
        val d = day.toLong()
        y -= if (m <= 2) 1 else 0
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun formatShortPt(): String {
        val monthShort = MONTH_NAMES_SHORT_PT.getOrElse(month - 1) { "" }
        return "$day $monthShort"
    }

    fun formatFullPt(): String {
        val monthFull = MONTH_NAMES_PT.getOrElse(month - 1) { "" }
        return "$day de $monthFull de $year"
    }

    fun formatShortLocalized(monthNames: Array<String>): String {
        val monthFull = monthNames.getOrElse(month - 1) { "" }
        return "$day ${monthFull.take(3)}"
    }

    fun formatFullLocalized(monthNames: Array<String>, languageTag: String): String {
        val monthFull = monthNames.getOrElse(month - 1) { "" }
        return when (languageTag.lowercase()) {
            "pt", "es" -> "$day de $monthFull de $year"
            "de" -> "$day. $monthFull $year"
            "en" -> "$monthFull $day, $year"
            else -> "$day $monthFull $year"
        }
    }

    companion object {
        val MONTH_NAMES_PT = listOf(
            "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
            "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
        )
        val MONTH_NAMES_SHORT_PT = listOf(
            "Jan", "Fev", "Mar", "Abr", "Mai", "Jun",
            "Jul", "Ago", "Set", "Out", "Nov", "Dez"
        )
        val WEEKDAYS_SHORT_PT = listOf("Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom")

        fun fromEpochDay(epochDay: Long): SimpleDate {
            val z = epochDay + 719468
            val era = (if (z >= 0) z else z - 146096) / 146097
            val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
            var y = yoe + era * 400
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val d = doy - (153 * mp + 2) / 5 + 1
            val m = mp + (if (mp < 10) 3 else -9)
            y += if (m <= 2) 1 else 0
            return SimpleDate(y.toInt(), m.toInt(), d.toInt())
        }

        fun today(): SimpleDate {
            val cal = Calendar.getInstance(TimeZone.getDefault())
            return SimpleDate(
                year = cal.get(Calendar.YEAR),
                month = cal.get(Calendar.MONTH) + 1,
                day = cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        fun todayEpochDay(): Long = today().toEpochDay()

        fun daysInMonth(year: Int, month: Int): Int {
            return when (month) {
                1, 3, 5, 7, 8, 10, 12 -> 31
                4, 6, 9, 11 -> 30
                2 -> if ((year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)) 29 else 28
                else -> 30
            }
        }

        /** Monday = 1 .. Sunday = 7 */
        fun dayOfWeekIso(epochDay: Long): Int {
            // 1970-01-01 was Thursday (4)
            return ((epochDay + 3).mod(7)) + 1
        }
    }
}

enum class CyclePhase(
    val titlePt: String,
    val subtitlePt: String,
    @param:StringRes val titleRes: Int,
    @param:StringRes val subtitleRes: Int
) {
    MENSTRUATION("Menstruação", "Período menstrual registado", R.string.phase_menstruation_title, R.string.phase_menstruation_sub),
    PREDICTED_PERIOD("Período Previsto", "Estimativa para a próxima menstruação", R.string.phase_predicted_title, R.string.phase_predicted_sub),
    FOLLICULAR("Fase Folicular", "Energia em recuperação após o período", R.string.phase_follicular_title, R.string.phase_follicular_sub),
    FERTILE("Janela Fértil", "Probabilidade elevada de conceção", R.string.phase_fertile_title, R.string.phase_fertile_sub),
    OVULATION("Dia da Ovulação", "Pico máximo de fertilidade", R.string.phase_ovulation_title, R.string.phase_ovulation_sub),
    LUTEAL("Fase Lútea", "Fase pós-ovulação até ao próximo ciclo", R.string.phase_luteal_title, R.string.phase_luteal_sub),
    UNKNOWN("Sem registos", "Registe o último período para ver previsões", R.string.phase_unknown_title, R.string.phase_unknown_sub)
}

data class DayEvaluation(
    val epochDay: Long,
    val phase: CyclePhase,
    val cycleDay: Int?,
    val loggedEntry: CycleEntry?,
    val loggedTpmEntry: TpmEntry? = null,
    val activeTpmEntry: TpmEntry? = null,
    val isTpmActive: Boolean = false
)

data class OpenEntriesForDay(
    val openPeriodEntry: CycleEntry? = null,
    val openTpmEntry: TpmEntry? = null
)

data class CycleOverview(
    val currentPhase: CyclePhase,
    val currentCycleDay: Int?,
    val effectiveCycleLength: Int,
    val effectivePeriodLength: Int,
    val daysUntilNextPeriod: Int?,
    val nextPeriodStartEpochDay: Long?,
    val nextPeriodEndEpochDay: Long?,
    val ovulationEpochDay: Long?,
    val fertileWindowStartEpochDay: Long?,
    val fertileWindowEndEpochDay: Long?,
    val daysUntilOvulation: Int?,
    val isInFertileWindowToday: Boolean,
    val totalLoggedCycles: Int,
    val activeTpmEntry: TpmEntry? = null,
    val activeTpmDayNumber: Int? = null,
    val openPeriodEntry: CycleEntry? = null,
    val openTpmEntry: TpmEntry? = null
)

object CycleCalculator {

    private const val MAX_TPM_SPAN_DAYS = 14L

    fun calculateEffectiveCycleLength(profile: WomanProfile, sortedCyclesAsc: List<CycleEntry>): Int {
        val defaultLen = profile.averageCycleLength.toInt().coerceIn(18, 60)
        if (sortedCyclesAsc.size < 2) return defaultLen

        val intervals = sortedCyclesAsc.zipWithNext { a, b ->
            (b.startDateEpochDay - a.startDateEpochDay).toInt()
        }.filter { it in 18..60 }

        if (intervals.isEmpty()) return defaultLen
        return intervals.takeLast(4).average().toInt().coerceIn(18, 60)
    }

    fun calculateEffectivePeriodLength(profile: WomanProfile, sortedCyclesAsc: List<CycleEntry>): Int {
        val defaultLen = profile.averagePeriodLength.toInt().coerceIn(1, 15)
        val durations = sortedCyclesAsc.mapNotNull { entry ->
            entry.endDateEpochDay?.let { end ->
                (end - entry.startDateEpochDay + 1).toInt().takeIf { it in 1..15 }
            }
        }
        if (durations.isEmpty()) return defaultLen
        return durations.takeLast(4).average().toInt().coerceIn(1, 15)
    }

    private fun resolveActiveTpmForDay(
        sortedCyclesAsc: List<CycleEntry>,
        sortedTpmAsc: List<TpmEntry>,
        targetEpochDay: Long,
        phase: CyclePhase
    ): Pair<TpmEntry?, TpmEntry?> {
        val loggedAtDay = sortedTpmAsc.firstOrNull { it.startDateEpochDay == targetEpochDay }
        if (phase == CyclePhase.MENSTRUATION) {
            return loggedAtDay to null
        }
        val candidate = sortedTpmAsc.lastOrNull { it.startDateEpochDay <= targetEpochDay }
            ?: return loggedAtDay to null

        val nextPeriodStart = sortedCyclesAsc
            .firstOrNull { it.startDateEpochDay > candidate.startDateEpochDay }
            ?.startDateEpochDay
        val nextTpmStart = sortedTpmAsc
            .firstOrNull { it.startDateEpochDay > candidate.startDateEpochDay }
            ?.startDateEpochDay

        val maxAllowedEnd = if (candidate.endDateEpochDay != null) {
            minOf(
                candidate.endDateEpochDay,
                nextTpmStart?.minus(1) ?: Long.MAX_VALUE
            )
        } else {
            minOf(
                nextPeriodStart?.minus(1) ?: Long.MAX_VALUE,
                nextTpmStart?.minus(1) ?: Long.MAX_VALUE,
                candidate.startDateEpochDay + MAX_TPM_SPAN_DAYS - 1
            )
        }
        val active = candidate.takeIf { targetEpochDay in candidate.startDateEpochDay..maxAllowedEnd }
        return loggedAtDay to active
    }

    fun findOpenEntriesForDay(
        cycles: List<CycleEntry>,
        tpmEntries: List<TpmEntry>,
        targetEpochDay: Long
    ): OpenEntriesForDay {
        val sortedAsc = cycles.sortedBy { it.startDateEpochDay }
        val sortedTpmAsc = tpmEntries.sortedBy { it.startDateEpochDay }
        val lastStartedCycle = sortedAsc.lastOrNull { it.startDateEpochDay <= targetEpochDay }
        val openPeriodEntry = lastStartedCycle?.takeIf {
            it.endDateEpochDay == null && targetEpochDay <= it.startDateEpochDay + 20L
        }
        val lastStartedTpm = sortedTpmAsc.lastOrNull { it.startDateEpochDay <= targetEpochDay }
        val openTpmEntry = lastStartedTpm?.takeIf { tpm ->
            tpm.endDateEpochDay == null &&
                targetEpochDay <= tpm.startDateEpochDay + 20L &&
                (lastStartedCycle == null || lastStartedCycle.startDateEpochDay <= tpm.startDateEpochDay)
        }
        return OpenEntriesForDay(openPeriodEntry = openPeriodEntry, openTpmEntry = openTpmEntry)
    }

    fun computeOverview(
        profile: WomanProfile,
        cycles: List<CycleEntry>,
        todayEpochDay: Long = SimpleDate.todayEpochDay(),
        tpmEntries: List<TpmEntry> = emptyList()
    ): CycleOverview {
        val sortedAsc = cycles.sortedBy { it.startDateEpochDay }
        val sortedTpmAsc = tpmEntries.sortedBy { it.startDateEpochDay }
        val cycleLen = calculateEffectiveCycleLength(profile, sortedAsc)
        val periodLen = calculateEffectivePeriodLength(profile, sortedAsc)
        val lutealLen = profile.lutealPhaseLength.toInt().coerceIn(10, 18)

        val todayEval = evaluateDay(profile, sortedAsc, todayEpochDay, sortedTpmAsc)
        val (_, activeTodayTpm) = resolveActiveTpmForDay(
            sortedCyclesAsc = sortedAsc,
            sortedTpmAsc = sortedTpmAsc,
            targetEpochDay = todayEpochDay,
            phase = todayEval.phase
        )
        val activeTpmDay = activeTodayTpm?.let { (todayEpochDay - it.startDateEpochDay + 1).toInt() }

        val (openPeriodEntry, openTpmEntry) = findOpenEntriesForDay(
            cycles = sortedAsc,
            tpmEntries = sortedTpmAsc,
            targetEpochDay = todayEpochDay
        )

        if (sortedAsc.isEmpty()) {
            return CycleOverview(
                currentPhase = CyclePhase.UNKNOWN,
                currentCycleDay = null,
                effectiveCycleLength = cycleLen,
                effectivePeriodLength = periodLen,
                daysUntilNextPeriod = null,
                nextPeriodStartEpochDay = null,
                nextPeriodEndEpochDay = null,
                ovulationEpochDay = null,
                fertileWindowStartEpochDay = null,
                fertileWindowEndEpochDay = null,
                daysUntilOvulation = null,
                isInFertileWindowToday = false,
                totalLoggedCycles = 0,
                activeTpmEntry = activeTodayTpm,
                activeTpmDayNumber = activeTpmDay,
                openPeriodEntry = openPeriodEntry,
                openTpmEntry = openTpmEntry
            )
        }

        val lastCycle = sortedAsc.last()
        var currentCycleStart = lastCycle.startDateEpochDay

        // Project forward if today is past the end of the last logged cycle
        var nextPeriodStart = currentCycleStart + cycleLen
        while (todayEpochDay >= nextPeriodStart) {
            currentCycleStart = nextPeriodStart
            nextPeriodStart = currentCycleStart + cycleLen
        }

        val ovulationDay = nextPeriodStart - lutealLen
        val fertileStart = ovulationDay - 5
        val fertileEnd = ovulationDay + 1

        val daysToPeriod = (nextPeriodStart - todayEpochDay).toInt().coerceAtLeast(0)
        val daysToOvulation = (ovulationDay - todayEpochDay).toInt()
        val cycleDay = if (todayEpochDay >= lastCycle.startDateEpochDay) {
            (todayEpochDay - currentCycleStart + 1).toInt()
        } else null

        return CycleOverview(
            currentPhase = todayEval.phase,
            currentCycleDay = cycleDay,
            effectiveCycleLength = cycleLen,
            effectivePeriodLength = periodLen,
            daysUntilNextPeriod = daysToPeriod,
            nextPeriodStartEpochDay = nextPeriodStart,
            nextPeriodEndEpochDay = nextPeriodStart + periodLen - 1,
            ovulationEpochDay = ovulationDay,
            fertileWindowStartEpochDay = fertileStart,
            fertileWindowEndEpochDay = fertileEnd,
            daysUntilOvulation = daysToOvulation,
            isInFertileWindowToday = todayEpochDay in fertileStart..fertileEnd,
            totalLoggedCycles = sortedAsc.size,
            activeTpmEntry = activeTodayTpm,
            activeTpmDayNumber = activeTpmDay,
            openPeriodEntry = openPeriodEntry,
            openTpmEntry = openTpmEntry
        )
    }

    fun evaluateDay(
        profile: WomanProfile,
        cycles: List<CycleEntry>,
        targetEpochDay: Long,
        tpmEntries: List<TpmEntry> = emptyList()
    ): DayEvaluation {
        val sortedAsc = cycles.sortedBy { it.startDateEpochDay }
        val sortedTpmAsc = tpmEntries.sortedBy { it.startDateEpochDay }

        if (sortedAsc.isEmpty()) {
            val (loggedTpm, activeTpm) = resolveActiveTpmForDay(
                sortedCyclesAsc = sortedAsc,
                sortedTpmAsc = sortedTpmAsc,
                targetEpochDay = targetEpochDay,
                phase = CyclePhase.UNKNOWN
            )
            return DayEvaluation(
                epochDay = targetEpochDay,
                phase = CyclePhase.UNKNOWN,
                cycleDay = null,
                loggedEntry = null,
                loggedTpmEntry = loggedTpm,
                activeTpmEntry = activeTpm,
                isTpmActive = activeTpm != null
            )
        }

        val cycleLen = calculateEffectiveCycleLength(profile, sortedAsc)
        val periodLen = calculateEffectivePeriodLength(profile, sortedAsc)
        val lutealLen = profile.lutealPhaseLength.toInt().coerceIn(10, 18)

        // 1. Check exact logged period entries first
        for (entry in sortedAsc) {
            val endDay = entry.endDateEpochDay ?: (entry.startDateEpochDay + periodLen - 1)
            if (targetEpochDay in entry.startDateEpochDay..endDay) {
                val cDay = (targetEpochDay - entry.startDateEpochDay + 1).toInt()
                val (loggedTpm, activeTpm) = resolveActiveTpmForDay(
                    sortedCyclesAsc = sortedAsc,
                    sortedTpmAsc = sortedTpmAsc,
                    targetEpochDay = targetEpochDay,
                    phase = CyclePhase.MENSTRUATION
                )
                return DayEvaluation(
                    epochDay = targetEpochDay,
                    phase = CyclePhase.MENSTRUATION,
                    cycleDay = cDay,
                    loggedEntry = entry,
                    loggedTpmEntry = loggedTpm,
                    activeTpmEntry = activeTpm,
                    isTpmActive = activeTpm != null
                )
            }
        }

        // 2. Find the cycle anchor containing targetEpochDay
        val lastCycle = sortedAsc.last()
        val anchorBefore = sortedAsc.lastOrNull { it.startDateEpochDay <= targetEpochDay }

        if (anchorBefore == null) {
            val (loggedTpm, activeTpm) = resolveActiveTpmForDay(
                sortedCyclesAsc = sortedAsc,
                sortedTpmAsc = sortedTpmAsc,
                targetEpochDay = targetEpochDay,
                phase = CyclePhase.UNKNOWN
            )
            return DayEvaluation(
                epochDay = targetEpochDay,
                phase = CyclePhase.UNKNOWN,
                cycleDay = null,
                loggedEntry = null,
                loggedTpmEntry = loggedTpm,
                activeTpmEntry = activeTpm,
                isTpmActive = activeTpm != null
            )
        }

        val anchorIndex = sortedAsc.indexOf(anchorBefore)
        val cycleStart: Long
        val nextStart: Long

        if (anchorIndex < sortedAsc.lastIndex) {
            cycleStart = anchorBefore.startDateEpochDay
            nextStart = sortedAsc[anchorIndex + 1].startDateEpochDay
        } else {
            // In or after the last logged cycle: project future repeating cycles up to +18 months
            var start = lastCycle.startDateEpochDay
            var next = start + cycleLen
            var guard = 0
            while (targetEpochDay >= next && guard < 24) {
                start = next
                next = start + cycleLen
                guard++
            }
            cycleStart = start
            nextStart = next

            // If targetEpochDay falls inside a projected period
            if (cycleStart > lastCycle.startDateEpochDay && targetEpochDay in cycleStart..(cycleStart + periodLen - 1)) {
                val cDay = (targetEpochDay - cycleStart + 1).toInt()
                val (loggedTpm, activeTpm) = resolveActiveTpmForDay(
                    sortedCyclesAsc = sortedAsc,
                    sortedTpmAsc = sortedTpmAsc,
                    targetEpochDay = targetEpochDay,
                    phase = CyclePhase.PREDICTED_PERIOD
                )
                return DayEvaluation(
                    epochDay = targetEpochDay,
                    phase = CyclePhase.PREDICTED_PERIOD,
                    cycleDay = cDay,
                    loggedEntry = null,
                    loggedTpmEntry = loggedTpm,
                    activeTpmEntry = activeTpm,
                    isTpmActive = activeTpm != null
                )
            }
        }

        val cycleDay = (targetEpochDay - cycleStart + 1).toInt()
        val ovulationDay = nextStart - lutealLen
        val fertileStart = ovulationDay - 5
        val fertileEnd = ovulationDay + 1

        val phase = when {
            targetEpochDay == ovulationDay -> CyclePhase.OVULATION
            targetEpochDay in fertileStart..fertileEnd -> CyclePhase.FERTILE
            targetEpochDay > fertileEnd && targetEpochDay < nextStart -> CyclePhase.LUTEAL
            else -> CyclePhase.FOLLICULAR
        }

        val (loggedTpm, activeTpm) = resolveActiveTpmForDay(
            sortedCyclesAsc = sortedAsc,
            sortedTpmAsc = sortedTpmAsc,
            targetEpochDay = targetEpochDay,
            phase = phase
        )
        return DayEvaluation(
            epochDay = targetEpochDay,
            phase = phase,
            cycleDay = cycleDay,
            loggedEntry = null,
            loggedTpmEntry = loggedTpm,
            activeTpmEntry = activeTpm,
            isTpmActive = activeTpm != null
        )
    }
}
