package com.pulsenews.reader.util

import android.util.Log

/** A single diagnostic record. Messages must already be free of URLs and user content. */
data class DiagnosticEvent(
    val level: String,
    val tag: String,
    val message: String,
)

/** Test seam for privacy-safe diagnostics. */
fun interface DiagnosticSink {
    fun record(event: DiagnosticEvent)
}

/**
 * Privacy-safe diagnostics for background work and failures.
 *
 * Logs only static component/action text plus the exception class name, redacting URLs, emails,
 * tokens and anything that looks like a query string. Story titles, article text, feed URLs,
 * search terms and keyword filters are never passed here.
 */
object Diagnostics {
    private val URL_RE = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE)
    private val EMAIL_RE = Regex("""[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}""")
    private val QUERY_RE = Regex("""\?[^\s]*""")
    private val LONG_TOKEN_RE = Regex("""\b[A-Za-z0-9_~+/=-]{32,}\b""")
    private val WHITESPACE_RE = Regex("""\s+""")
    private val MAX_TEXT = 160

    @Volatile
    var sink: DiagnosticSink = DiagnosticSink { event ->
        when (event.level) {
            "I" -> Log.i("Pulse/${event.tag}", event.message)
            else -> Log.w("Pulse/${event.tag}", event.message)
        }
    }

    fun info(tag: String, message: String, error: Throwable? = null) {
        emit("I", tag, message, error)
    }

    fun warn(tag: String, message: String, error: Throwable? = null) {
        emit("W", tag, message, error)
    }

    /** Redacts URLs, emails, query strings and long tokens, then bounds the length. */
    fun redact(text: String): String {
        var clean = URL_RE.replace(text, "[url]")
        clean = EMAIL_RE.replace(clean, "[email]")
        clean = QUERY_RE.replace(clean, "")
        clean = LONG_TOKEN_RE.replace(clean, "[token]")
        clean = WHITESPACE_RE.replace(clean, " ").trim()
        return if (clean.length <= MAX_TEXT) clean else clean.take(MAX_TEXT - 1).trimEnd() + "…"
    }

    /** Exception class/cause chain only; raw exception messages can contain URLs or content. */
    fun errorSummary(error: Throwable): String {
        val names = ArrayList<String>()
        var current: Throwable? = error
        while (current != null && names.size < 3) {
            val name = current.javaClass.simpleName.ifBlank { current.javaClass.name }
            if (name !in names) names.add(name)
            if (current.cause === current) break
            current = current.cause
        }
        return names.joinToString(" -> ")
    }

    private fun emit(level: String, tag: String, message: String, error: Throwable?) {
        val safeMessage = redact(message)
        val full = if (error == null) safeMessage else "$safeMessage (${errorSummary(error)})"
        try {
            sink.record(DiagnosticEvent(level, tag, full))
        } catch (_: Throwable) {
            // Diagnostics must never break the app.
        }
    }
}
