package com.pulsenews.reader.util

import android.content.Context
import com.pulsenews.reader.R
import java.net.URI
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.TemporalAccessor
import java.time.temporal.TemporalQueries
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private val WORD_RE = Regex("[\\p{L}\\p{N}]+")
private val WHITESPACE_RE = Regex("\\s+")
private val CLOCK_FORMATS = ConcurrentHashMap<Locale, DateTimeFormatter>()
private fun clockFormat(): DateTimeFormatter =
    CLOCK_FORMATS.computeIfAbsent(Locale.getDefault()) { DateTimeFormatter.ofPattern("HH:mm", it) }
private val LOCAL_DATE_FORMATS = listOf(
    "yyyy-MM-dd HH:mm:ss",
    "yyyy-MM-dd'T'HH:mm:ss",
    "yyyy-MM-dd",
    "EEE, dd MMM yyyy HH:mm:ss zzz",
    "dd MMM yyyy HH:mm:ss Z",
).map { DateTimeFormatter.ofPattern(it, Locale.US) }

/** Cluster key: the first six words of a headline, case/punctuation-insensitive. */
fun titleKey(title: String): String =
    WORD_RE.findAll(title.lowercase(Locale.ROOT)).take(6).joinToString(" ") { it.value }

fun cleanInlineText(text: String): String =
    text.replace(WHITESPACE_RE, " ").trim()

private val ZONE_FIXES = listOf(
    "+05:30" to "+0530", "+00:00" to "+0000",
    " EST" to " -0500", " EDT" to " -0400",
    " CST" to " -0600", " CDT" to " -0500",
    " MST" to " -0700", " MDT" to " -0600",
    " PST" to " -0800", " PDT" to " -0700",
    " UT" to " +0000",
)

/** RSS pubDate, Atom/dc dates and ISO timestamps, all as epoch milliseconds (UTC default). */
fun parseTime(raw: String?): Long {
    var text = raw?.trim().orEmpty()
    if (text.isEmpty()) return 0L
    ZONE_FIXES.forEach { (a, b) -> text = text.replace(a, b) }
    text = text.replace(WHITESPACE_RE, " ")

    try {
        return ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME)
            .toInstant().toEpochMilli()
    } catch (_: DateTimeParseException) {
    }
    try {
        val parsed: TemporalAccessor = DateTimeFormatter.ISO_DATE_TIME.parseBest(
            text,
            { q: TemporalAccessor -> ZonedDateTime.from(q) },
            { q: TemporalAccessor -> LocalDateTime.from(q) },
        )
        return when (parsed) {
            is ZonedDateTime -> parsed.toInstant().toEpochMilli()
            is LocalDateTime -> parsed.toInstant(ZoneOffset.UTC).toEpochMilli()
            else -> 0L
        }
    } catch (_: Exception) {
    }
    for (fmt in LOCAL_DATE_FORMATS) {
        try {
            val parsed = fmt.parseBest(
                text,
                { q: TemporalAccessor -> ZonedDateTime.from(q) },
                { q: TemporalAccessor -> LocalDateTime.from(q) },
                { q: TemporalAccessor -> LocalDate.from(q) },
            )
            return when (parsed) {
                is ZonedDateTime -> parsed.toInstant().toEpochMilli()
                is LocalDateTime -> parsed.toInstant(ZoneOffset.UTC).toEpochMilli()
                is LocalDate -> parsed.atTime(LocalTime.MIDNIGHT).toInstant(ZoneOffset.UTC).toEpochMilli()
                else -> 0L
            }
        } catch (_: Exception) {
        }
    }
    return try {
        Instant.parse(text).toEpochMilli()
    } catch (_: Exception) {
        0L
    }
}

fun timeAgo(context: Context, time: Long, now: Long = System.currentTimeMillis()): String {
    if (time <= 0L) return ""
    val diff = (now - time).coerceAtLeast(0L)
    val minutes = diff / 60_000L
    return when {
        minutes < 1 -> context.getString(R.string.just_now)
        minutes < 60 -> context.getString(R.string.minutes_short, minutes)
        minutes < 24 * 60 -> context.getString(R.string.hours_short, minutes / 60)
        else -> context.getString(R.string.days_short, minutes / (24 * 60))
    }
}

fun formatClock(time: Long): String {
    if (time <= 0L) return "--:--"
    return clockFormat().format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()))
}

fun todayDate(now: Long = System.currentTimeMillis()): LocalDate =
    Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).toLocalDate()

fun todayKey(now: Long = System.currentTimeMillis()): String = todayDate(now).toString()

fun hostOf(url: String): String {
    return try {
        URI(url).host?.removePrefix("www.") ?: url
    } catch (_: Exception) {
        Regex("^https?://(?:www\\.)?([^/]+)").find(url)?.groupValues?.get(1) ?: url
    }
}

fun upgradeHttps(url: String): String =
    if (url.startsWith("http://")) "https://" + url.substring(7) else url

fun isValidFeedUrl(url: String): Boolean {
    if (!url.startsWith("https://")) return false
    return try {
        !URI(url).host.isNullOrBlank()
    } catch (_: Exception) {
        false
    }
}

/** True only for absolute http(s) URLs with a host; used before opening external links. */
fun isWebUrl(url: String): Boolean = try {
    val uri = URI(url)
    val scheme = uri.scheme
    (scheme.equals("http", ignoreCase = true) || scheme.equals("https", ignoreCase = true)) &&
        !uri.host.isNullOrBlank()
} catch (_: Exception) {
    false
}

fun ellipsize(text: String, max: Int): String =
    if (text.length <= max) text else text.substring(0, max - 1).trimEnd() + "…"
