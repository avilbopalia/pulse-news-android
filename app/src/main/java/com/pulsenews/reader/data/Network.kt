package com.pulsenews.reader.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class Network {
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

    suspend fun get(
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

    suspend fun postJson(url: String, json: String, headers: Map<String, String>): HttpResult =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json")
                .post(json.toRequestBody("application/json; charset=utf-8".toMediaType()))
            headers.forEach { (k, v) -> builder.header(k, v) }
            execute(builder.build())
        }

    private fun execute(request: Request): HttpResult {
        client.newCall(request).execute().use { response ->
            val body = response.body
            val text = if (body == null) "" else {
                if (body.contentLength() > 8 * 1024 * 1024) {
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
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; PulseNews/1.0) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
    }
}
