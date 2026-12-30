package com.pulsenews.reader.data

import com.pulsenews.reader.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

open class Network {
    data class HttpResult(
        val code: Int,
        val body: String,
        val etag: String = "",
        val lastModified: String = "",
        val contentType: String = "",
    ) {
        val successful: Boolean get() = code in 200..299
    }

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    open suspend fun get(
        url: String,
        headers: Map<String, String> = emptyMap(),
        etag: String = "",
        lastModified: String = "",
    ): HttpResult = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9")
        headers.forEach { (k, v) -> builder.header(k, v) }
        if (etag.isNotBlank()) builder.header("If-None-Match", etag)
        if (lastModified.isNotBlank()) builder.header("If-Modified-Since", lastModified)
        execute(builder.build())
    }

    private fun execute(request: Request): HttpResult {
        client.newCall(request).execute().use { response ->
            val body = response.body
            val text = if (body == null) "" else {
                if (body.contentLength() > MAX_BODY_BYTES) {
                    throw IllegalArgumentException("response too large")
                }
                // contentLength() is -1 for chunked responses, so also bound the actual read:
                // request(MAX+1) buffers at most MAX+1 bytes and returns false once EOF is reached.
                if (body.source().request(MAX_BODY_BYTES + 1L)) {
                    throw IllegalArgumentException("response too large")
                }
                body.string()
            }
            return HttpResult(
                code = response.code,
                body = text,
                etag = response.header("ETag").orEmpty(),
                lastModified = response.header("Last-Modified").orEmpty(),
                contentType = response.header("Content-Type").orEmpty(),
            )
        }
    }

    companion object {
        private const val MAX_BODY_BYTES = 8L * 1024 * 1024

        // Clean reader UA: browser-like strings trigger 403/Cloudflare challenges on Guardian and ThePrint.
        val USER_AGENT = "PulseNews/${BuildConfig.VERSION_NAME} (Android; RSS reader)"
    }
}
