package com.xcluice.oreogem.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/** Official Gemini API over plain HTTPS + SSE. Light enough for Android 8. */
object GeminiApiClient {
    private fun modelName(id: String) = when (id) {
        "gemini-pro" -> "gemini-pro-latest"
        "gemini-flash-lite" -> "gemini-flash-lite-latest"
        else -> "gemini-flash-latest"
    }

    suspend fun stream(
        apiKey: String,
        modelId: String,
        history: List<Pair<String, String>>,
        onFullText: suspend (String) -> Unit,
        onError: suspend (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val contents = JSONArray()
        history.forEach { (role, text) ->
            contents.put(
                JSONObject()
                    .put("role", if (role == "user") "user" else "model")
                    .put("parts", JSONArray().put(JSONObject().put("text", text)))
            )
        }
        val body = JSONObject().put("contents", contents).toString()
        val url = "https://generativelanguage.googleapis.com/v1beta/models/${modelName(modelId)}:streamGenerateContent?alt=sse"
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 120_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("x-goog-api-key", apiKey.trim())
            }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code !in 200..299) {
                val raw = try {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                } catch (_: Exception) {
                    ""
                }
                val apiMsg = try {
                    JSONObject(raw).optJSONObject("error")?.optString("message", "").orEmpty()
                } catch (_: Exception) {
                    ""
                }
                val msg = when {
                    code == 429 -> "Free-tier limit reached. Wait a minute, or switch the model to Lite."
                    code == 400 && apiMsg.contains("API key", ignoreCase = true) ->
                        "That API key isn't valid. Check it in Settings."
                    code == 401 || code == 403 ->
                        "Gemini refused this key (HTTP $code). ${apiMsg.take(140)}"
                    else -> "Gemini error (HTTP $code). ${apiMsg.take(160)}"
                }
                onError(msg.trim())
                return@withContext
            }

            val sb = StringBuilder()
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { r ->
                while (currentCoroutineContext().isActive) {
                    val line = r.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val js = line.removePrefix("data:").trim()
                    if (js.isEmpty() || js == "[DONE]") continue
                    try {
                        val cands = JSONObject(js).optJSONArray("candidates") ?: continue
                        val parts = cands.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: continue
                        for (i in 0 until parts.length()) {
                            val pt = parts.optJSONObject(i) ?: continue
                            if (!pt.optBoolean("thought", false)) sb.append(pt.optString("text", ""))
                        }
                        onFullText(sb.toString())
                    } catch (_: Exception) {
                    }
                }
            }
            if (sb.isEmpty()) onError("Gemini returned an empty reply (possibly blocked by safety filters). Try rephrasing.")
        } catch (e: Exception) {
            if (currentCoroutineContext().isActive) onError(e.message ?: "Network error")
        } finally {
            conn?.disconnect()
        }
    }
}
