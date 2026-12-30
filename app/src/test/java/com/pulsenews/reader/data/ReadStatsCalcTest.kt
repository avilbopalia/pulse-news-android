package com.pulsenews.reader.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ReadStatsCalcTest {
    private val day = LocalDate.of(2026, 12, 20)

    @Test
    fun recordsFirstReadAndSameDayIncrementsWithoutShiftingHistory() {
        val first = ReadStatsCalc.record(ReadStats(), day)
        assertEquals("2026-12-20", first.day)
        assertEquals(1, first.count)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 1), first.hist)

        val second = ReadStatsCalc.record(first, day)
        assertEquals(2, second.count)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 2), second.hist)
    }

    @Test
    fun nextDayShiftsHistoryLeftAndResetsDailyCount() {
        val previous = ReadStats(day.toString(), 3, listOf(0, 0, 0, 0, 0, 1, 3))
        val result = ReadStatsCalc.record(previous, day.plusDays(1))

        assertEquals(1, result.count)
        assertEquals(listOf(0, 0, 0, 0, 1, 3, 1), result.hist)
    }

    @Test
    fun insertsZeroDaysForGapsAndResetsAfterFullWeek() {
        val previous = ReadStats(
            day = "2026-12-17",
            count = 4,
            hist = listOf(1, 2, 3, 4, 5, 6, 4),
        )
        val result = ReadStatsCalc.record(previous, LocalDate.of(2026, 12, 20))
        assertEquals("2026-12-20", result.day)
        assertEquals(1, result.count)
        // Dec 14..20: [4, 5, 6, 4, 0, 0, 1].
        assertEquals(listOf(4, 5, 6, 4, 0, 0, 1), result.hist)

        val longGap = ReadStatsCalc.record(
            ReadStats("2026-12-01", 5, listOf(1, 1, 1, 1, 1, 1, 5)),
            day,
        )
        assertEquals(1, longGap.count)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 1), longGap.hist)
    }

    @Test
    fun corruptBackwardsOrMalformedHistoryStartsFreshOrNormalizes() {
        val corrupt = ReadStatsCalc.record(ReadStats("", 99, listOf(1, 2, 3, 4, 5, 6, 7)), day)
        assertEquals(1, corrupt.count)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 1), corrupt.hist)

        val backwards = ReadStatsCalc.record(
            ReadStats("2026-12-25", 8, listOf(1, 2, 3, 4, 5, 6, 8)),
            day,
        )
        assertEquals(1, backwards.count)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 1), backwards.hist)

        val malformed = ReadStatsCalc.record(
            ReadStats("2026-12-19", 2, listOf(-1, 2)),
            day,
        )
        assertEquals(listOf(2, 0, 0, 0, 0, 0, 1), malformed.hist)
    }
}
