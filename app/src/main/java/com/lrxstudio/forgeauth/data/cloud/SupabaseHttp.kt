package com.lrxstudio.forgeauth.data.cloud

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * 零 SDK REST 层（源文档 §9）：纯 HttpURLConnection。
 * 请求头必带 apikey；401 → refresh 一次重试由上层（GoTrueAuth/SyncProvider）编排。
 */
class SupabaseHttp(
    private val urlProvider: () -> Pair<String, String>,   // (baseUrl, anonKey)
) {

    data class Resp(val status: Int, val body: String)

    class HttpError(val code: Int, body: String) : Exception("http $code: ${body.take(200)}")

    suspend fun post(
        path: String, jsonBody: String, bearer: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
    ): Resp = request("POST", path, jsonBody, bearer, headers = extraHeaders)

    suspend fun get(path: String, bearer: String? = null): Resp =
        request("GET", path, null, bearer, emptyMap())

    private suspend fun request(
        method: String, path: String, body: String?, bearer: String?, headers: Map<String, String>,
    ): Resp = withContext(Dispatchers.IO) {
        val (base, key) = urlProvider()
        val conn = URL(base + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("apikey", key)
            conn.setRequestProperty("Authorization", "Bearer ${bearer ?: key}")
            conn.setRequestProperty("Content-Type", "application/json")
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            Resp(status, stream?.bufferedReader()?.use { it.readText() }.orEmpty())
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        fun obj(s: String): JSONObject? = runCatching { JSONObject(s) }.getOrNull()
    }
}
