package com.pulsenews.reader.data

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/** Pure history update for reading statistics; all dates are local ISO dates (yyyy-MM-dd). */
object ReadStatsCalc {
    private const val DAYS = 7

    fun record(previous: ReadStats, today: LocalDate): ReadStats {
        val key = today.toString()
        val hist = normalize(previous.hist)
        if (previous.day == key) {
            val nextHist = hist.toMutableList()
            nextHist[DAYS - 1] = nextHist[DAYS - 1] + 1
            return ReadStats(key, previous.count.coerceAtLeast(0) + 1, nextHist)
        }

        val previousDay = try {
            LocalDate.parse(previous.day)
        } catch (_: DateTimeParseException) {
            null
        }
        // A blank/corrupt day or a clock moved backwards starts a fresh seven-day window.
        if (previousDay == null || previousDay >= today) {
            return ReadStats(key, 1, List(DAYS - 1) { 0 } + 1)
        }

        val gap = ChronoUnit.DAYS.between(previousDay, today).toInt()
        val nextHist = MutableList(DAYS) { 0 }
        if (gap < DAYS) {
            for (oldIndex in gap until DAYS) {
                nextHist[oldIndex - gap] = hist[oldIndex]
            }
        }
        nextHist[DAYS - 1] = nextHist[DAYS - 1] + 1
        return ReadStats(key, 1, nextHist)
    }

    private fun normalize(hist: List<Int>): List<Int> =
        List(DAYS) { index -> hist.getOrElse(index) { 0 }.coerceAtLeast(0) }
}
