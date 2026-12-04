package com.xcluice.oreogem.network

import com.xcluice.oreogem.data.ChatMessage
import com.xcluice.oreogem.data.HealthResult
import com.xcluice.oreogem.data.ServerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object ProxyClient {

    private fun cleanUrl(baseUrl: String): String = baseUrl.trim().trimEnd('/')

    private fun openConnection(
        endpoint: String,
        method: String,
        token: String,
        connectTimeoutMs: Int = 15_000,
        readTimeoutMs: Int = 90_000
    ): HttpURLConnection {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            setRequestProperty("Accept", "application/json, text/event-stream")
            setRequestProperty("User-Agent", "OreoGem-Android/1.0")
            if (token.isNotBlank()) {
                setRequestProperty("X-Proxy-Token", token.trim())
            }
            if (method == "POST") {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        return conn
    }

    suspend fun checkHealth(config: ServerConfig): HealthResult = withContext(Dispatchers.IO) {
        val base = cleanUrl(config.baseUrl)
        if (base.isBlank()) {
            return@withContext HealthResult(false, false, "Enter your Render or Termux server URL.")
        }
        var conn: HttpURLConnection? = null
        try {
            conn = openConnection("$base/health", "GET", config.accessToken, 15_000, 20_000)
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                val json = JSONObject(body)
                val ready = json.optBoolean("ready", false)
                val msg = json.optString("message", if (ready) "Connected & ready" else "Server reachable, cookies not set")
                HealthResult(true, ready, msg)
            } else {
                HealthResult(false, false, "HTTP $code: ${body.take(120)}")
            }
        } catch (e: Exception) {
            HealthResult(false, false, e.message ?: "Connection failed")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun fetchModels(config: ServerConfig): List<String> = withContext(Dispatchers.IO) {
        val base = cleanUrl(config.baseUrl)
        if (base.isBlank()) return@withContext defaultModels()
        var conn: HttpURLConnection? = null
        try {
            conn = openConnection("$base/v1/models", "GET", config.accessToken, 12_000, 15_000)
            if (conn.responseCode in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val arr = json.optJSONArray("models") ?: return@withContext defaultModels()
                val out = mutableListOf<String>()
                for (i in 0 until arr.length()) {
                    val m = arr.optString(i)
                    if (m.isNotBlank()) out.add(m)
                }
                if (out.isNotEmpty()) out else defaultModels()
            } else {
                defaultModels()
            }
        } catch (_: Exception) {
            defaultModels()
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun syncCookies(
        config: ServerConfig,
        psid: String,
        psidts: String
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val base = cleanUrl(config.baseUrl)
        if (base.isBlank()) return@withContext false to "Set your server URL first."
        var conn: HttpURLConnection? = null
        try {
            conn = openConnection("$base/v1/cookies", "POST", config.accessToken, 15_000, 35_000)
            val payload = JSONObject().apply {
                put("psid", psid.trim())
                put("psidts", psidts.trim())
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                it.write(payload.toString())
                it.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code in 200..299) {
                val json = JSONObject(body)
                true to json.optString("message", "Cookies synced and Gemini session ready.")
            } else {
                val detail = try {
                    JSONObject(body).optString("detail", body.take(140))
                } catch (_: Exception) {
                    body.take(140)
                }
                false to "HTTP $code: $detail"
            }
        } catch (e: Exception) {
            false to (e.message ?: "Cookie sync failed")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun streamChat(
        config: ServerConfig,
        chatId: String,
        model: String,
        message: String,
        history: List<ChatMessage>,
        onThought: suspend (String) -> Unit,
        onDelta: suspend (String) -> Unit,
        onError: suspend (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val base = cleanUrl(config.baseUrl)
        if (base.isBlank()) {
            onError("Server URL is not set. Open Server Settings to connect your Render or Termux proxy.")
            return@withContext
        }
        var conn: HttpURLConnection? = null
        try {
            conn = openConnection("$base/v1/chat/stream", "POST", config.accessToken, 20_000, 120_000)
            val histArr = JSONArray()
            history.takeLast(12).filter { !it.isError && it.content.isNotBlank() }.forEach { msg ->
                histArr.put(
                    JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                    }
                )
            }
            val payload = JSONObject().apply {
                put("chat_id", chatId)
                put("model", model)
                put("message", message)
                put("history", histArr)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                it.write(payload.toString())
                it.flush()
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val detail = try {
                    JSONObject(errBody).optString("detail", errBody.take(180))
                } catch (_: Exception) {
                    errBody.take(180)
                }
                onError("Server error ($code): ${detail.ifBlank { "Check your proxy & cookies." }}")
                return@withContext
            }

            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                var line: String?
                while (currentCoroutineContext().isActive) {
                    line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data.isEmpty() || data == "[DONE]") continue
                    try {
                        val event = JSONObject(data)
                        when (event.optString("type")) {
                            "thought" -> {
                                val t = event.optString("text", "")
                                if (t.isNotEmpty()) onThought(t)
                            }
                            "delta" -> {
                                val t = event.optString("text", "")
                                if (t.isNotEmpty()) onDelta(t)
                            }
                            "error" -> {
                                onError(event.optString("message", "Unknown proxy error"))
                                return@withContext
                            }
                            "done" -> return@withContext
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (e: Exception) {
            if (currentCoroutineContext().isActive) {
                onError(e.message ?: "Network error while streaming response.")
            }
        } finally {
            conn?.disconnect()
        }
    }

    fun defaultModels(): List<String> = listOf(
        "gemini-2.5-flash",
        "gemini-2.5-pro",
        "gemini-3.0-flash",
        "unspecified"
    )
}
