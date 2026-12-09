package com.xcluice.oreogem.network

import com.xcluice.oreogem.data.ChatSession
import com.xcluice.oreogem.data.SessionConfig
import com.xcluice.oreogem.data.SessionStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import kotlin.random.Random

data class StreamMeta(
    val cid: String,
    val rid: String,
    val rcid: String,
    val contextToken: String
)

object GeminiDirectClient {
    private const val INIT_URL = "https://gemini.google.com/app"
    private const val GENERATE_URL =
        "https://gemini.google.com/_/BardChatUi/data/assistant.lamda.BardFrontendService/StreamGenerate"
    private const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 8.1.0; Pixel 2) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val snlmRegex = Regex("\"SNlM0e\":\"([^\"]+)\"")
    private val blRegex = Regex("\"cfb2h\":\"([^\"]+)\"")
    private val sidRegex = Regex("\"FdrFJe\":\"([^\"]+)\"")
    private val artifactsRegex = Regex("https?://googleusercontent\\.com/(?:\\w+/)+\\d+\\n*")

    @Volatile private var accessToken: String = ""
    @Volatile private var buildLabel: String = ""
    @Volatile private var sessionId: String = ""
    @Volatile private var extraCookies: MutableMap<String, String> = mutableMapOf()
    @Volatile private var initializedForKey: String = ""
    @Volatile private var reqCounter: Int = Random.nextInt(100000, 900000)

    data class ModelOption(
        val id: String,
        val label: String,
        val modelHash: String?,
        val modelNumber: Int?
    )

    val models: List<ModelOption> = listOf(
        ModelOption("auto", "Gemini Auto (Guest / Account)", null, null),
        ModelOption("gemini-flash", "Gemini Flash", "fbb127bbb056c959", 1),
        ModelOption("gemini-pro", "Gemini Pro", "9d8ca3786ebdfbea", 3),
        ModelOption("gemini-flash-lite", "Gemini Flash Lite", "cf41b0e0dd7d53e5", 6)
    )

    private fun buildCookieHeader(config: SessionConfig): String {
        val map = LinkedHashMap<String, String>()
        config.rawCookies.split(";").forEach { part ->
            val i = part.indexOf('=')
            if (i > 0) map[part.substring(0, i).trim()] = part.substring(i + 1).trim()
        }
        map.putAll(extraCookies)
        if (config.psid.isNotBlank()) map["__Secure-1PSID"] = config.psid.trim()
        if (config.psidts.isNotBlank()) map["__Secure-1PSIDTS"] = config.psidts.trim()
        return map.entries.joinToString("; ") { "${it.key}=${it.value}" }
    }

    private fun captureResponseCookies(conn: HttpURLConnection) {
        val headers = conn.headerFields["Set-Cookie"] ?: conn.headerFields["set-cookie"] ?: return
        for (raw in headers) {
            val pair = raw.substringBefore(";").trim()
            val eq = pair.indexOf('=')
            if (eq > 0) {
                val k = pair.substring(0, eq).trim()
                val v = pair.substring(eq + 1).trim()
                if (k.isNotEmpty() && v.isNotEmpty()) {
                    extraCookies[k] = v
                }
            }
        }
    }

    suspend fun initSession(config: SessionConfig, force: Boolean = false): SessionStatus =
        withContext(Dispatchers.IO) {
            val key = "${config.psid.trim()}|${config.psidts.trim()}|${config.rawCookies.length}"
            if (!force && initializedForKey == key && (buildLabel.isNotBlank() || accessToken.isNotBlank())) {
                val isGuest = accessToken.isBlank()
                return@withContext SessionStatus(
                    connected = true,
                    isGuest = isGuest,
                    message = if (isGuest) "Direct Guest Mode ready" else "Signed-in Gemini session ready"
                )
            }

            if (force) {
                extraCookies.clear()
                accessToken = ""
                buildLabel = ""
                sessionId = ""
            }

            var conn: HttpURLConnection? = null
            try {
                conn = (URL(INIT_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 20_000
                    setRequestProperty("User-Agent", USER_AGENT)
                    setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                    val cookieStr = buildCookieHeader(config)
                    if (cookieStr.isNotBlank()) {
                        setRequestProperty("Cookie", cookieStr)
                    }
                }
                val code = conn.responseCode
                captureResponseCookies(conn)
                val html = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (code !in 200..299) {
                    return@withContext SessionStatus(false, !config.hasCookies, "Gemini returned HTTP $code")
                }

                accessToken = snlmRegex.find(html)?.groupValues?.getOrNull(1).orEmpty()
                buildLabel = blRegex.find(html)?.groupValues?.getOrNull(1).orEmpty()
                sessionId = sidRegex.find(html)?.groupValues?.getOrNull(1).orEmpty()
                initializedForKey = key

                return@withContext when {
                    accessToken.isNotBlank() -> SessionStatus(
                        connected = true,
                        isGuest = false,
                        message = "Signed-in Gemini session ready"
                    )
                    config.hasCookies -> SessionStatus(
                        connected = true,
                        isGuest = true,
                        message = "Cookies expired — running in Guest Mode (paste fresh cookies to sign in)"
                    )
                    else -> SessionStatus(
                        connected = true,
                        isGuest = true,
                        message = "Direct Guest Mode ready (no cookies or API key needed)"
                    )
                }
            } catch (e: Exception) {
                SessionStatus(false, !config.hasCookies, e.message ?: "Failed to reach gemini.google.com")
            } finally {
                conn?.disconnect()
            }
        }

    suspend fun streamMessage(
        config: SessionConfig,
        session: ChatSession,
        prompt: String,
        onThought: suspend (String) -> Unit,
        onFullText: suspend (String) -> Unit,
        onMeta: suspend (StreamMeta) -> Unit,
        onError: suspend (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        val status = initSession(config, force = false)
        if (!status.connected) {
            onError("Could not connect to Gemini directly: ${status.message}")
            return@withContext
        }

        val uuidVal = UUID.randomUUID().toString().uppercase()
        val chosen = models.firstOrNull { it.id == config.selectedModel } ?: models.first()
        val useModelHeader = !status.isGuest && chosen.modelHash != null && chosen.modelNumber != null

        val innerList = JSONArray()
        for (i in 0 until 81) innerList.put(org.json.JSONObject.NULL)

        val messageContent = JSONArray().apply {
            put(prompt)
            put(0)
            put(org.json.JSONObject.NULL)
            put(org.json.JSONObject.NULL)
            put(org.json.JSONObject.NULL)
            put(org.json.JSONObject.NULL)
            put(0)
        }
        val metadataArr = JSONArray().apply {
            put(session.cid)
            put(session.rid)
            put(session.rcid)
            put(org.json.JSONObject.NULL)
            put(org.json.JSONObject.NULL)
            put(org.json.JSONObject.NULL)
            put(org.json.JSONObject.NULL)
            put(org.json.JSONObject.NULL)
            put(org.json.JSONObject.NULL)
            put(session.contextToken)
        }

        innerList.put(0, messageContent)
        innerList.put(1, JSONArray().put("en"))
        innerList.put(2, metadataArr)
        innerList.put(6, JSONArray().put(1))
        innerList.put(7, 1) // streaming flag
        innerList.put(10, 1)
        innerList.put(11, 0)
        innerList.put(17, JSONArray().put(JSONArray().put(0)))
        innerList.put(18, 0)
        innerList.put(27, 1)
        innerList.put(30, JSONArray().put(4))
        innerList.put(41, JSONArray().put(1))
        innerList.put(53, 0)
        innerList.put(59, uuidVal)
        innerList.put(61, JSONArray())
        innerList.put(68, 1)
        innerList.put(79, if (useModelHeader) chosen.modelNumber!! else 1)
        innerList.put(80, 1)

        val outerReq = JSONArray().apply {
            put(org.json.JSONObject.NULL)
            put(innerList.toString())
        }

        reqCounter += 100000
        val query = StringBuilder("hl=en&_reqid=$reqCounter&rt=c")
        if (buildLabel.isNotBlank()) {
            query.append("&bl=").append(URLEncoder.encode(buildLabel, "UTF-8"))
        }
        if (sessionId.isNotBlank()) {
            query.append("&f.sid=").append(URLEncoder.encode(sessionId, "UTF-8"))
        }

        val formBody = buildString {
            append("at=").append(URLEncoder.encode(accessToken, "UTF-8"))
            append("&f.req=").append(URLEncoder.encode(outerReq.toString(), "UTF-8"))
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL("$GENERATE_URL?$query").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 120_000
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded;charset=utf-8")
                setRequestProperty("Origin", "https://gemini.google.com")
                setRequestProperty("Referer", "https://gemini.google.com/")
                setRequestProperty("X-Same-Domain", "1")
                setRequestProperty("x-goog-ext-525005358-jspb", "[\"$uuidVal\",1]")
                if (useModelHeader) {
                    val mHeader =
                        "[1,null,null,null,\"${chosen.modelHash}\",null,null,0,[4,5,6,8],null,null,1,null,null,${chosen.modelNumber},1,\"$sessionId\"]"
                    setRequestProperty("x-goog-ext-525001261-jspb", mHeader)
                    setRequestProperty("x-goog-ext-73010989-jspb", "[0]")
                    setRequestProperty("x-goog-ext-73010990-jspb", "[0,0,0]")
                }
                val cookieStr = buildCookieHeader(config)
                if (cookieStr.isNotBlank()) {
                    setRequestProperty("Cookie", cookieStr)
                }
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                it.write(formBody)
                it.flush()
            }

            val code = conn.responseCode
            captureResponseCookies(conn)
            if (code !in 200..299) {
                val body = try {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                } catch (_: Exception) {
                    ""
                }
                val snippet = body.replace(Regex("\\s+"), " ").take(160)
                val msg = when {
                    accessToken.isBlank() ->
                        "Gemini needs you signed in to chat from here (HTTP $code, no session token). Open Settings and tap Sign in with Google, or sign in again."
                    code == 401 || code == 403 ->
                        "Your Google session expired (HTTP $code). Sign out and sign in again in Settings."
                    else ->
                        "Gemini rejected the request (HTTP $code, ${if (status.isGuest) "guest" else "signed in"}, model ${chosen.id}). $snippet"
                }
                onError(msg)
                return@withContext
            }

            var cid = session.cid
            var rid = session.rid
            var rcid = session.rcid
            var ctxTok = session.contextToken
            var gotText = false

            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                var line: String?
                while (currentCoroutineContext().isActive) {
                    line = reader.readLine() ?: break
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || trimmed == ")]}'" || trimmed.all { it.isDigit() }) continue
                    if (!trimmed.startsWith("[")) continue

                    try {
                        val envelope = JSONArray(trimmed)
                        for (i in 0 until envelope.length()) {
                            val part = envelope.optJSONArray(i) ?: continue
                            val errCode = part.optJSONArray(5)?.optJSONArray(2)?.optJSONArray(0)?.optInt(1, 0) ?: 0
                            if (errCode != 0 && !gotText) {
                                val msg = when (errCode) {
                                    1037 -> "Usage limit reached for this model. Try switching to Auto or Flash."
                                    1060 -> "Temporarily rate-limited by Google. Try again in a moment."
                                    else -> "Gemini returned error code $errCode. Try pasting fresh cookies in Settings."
                                }
                                onError(msg)
                                return@withContext
                            }

                            val innerJsonStr = part.optString(2, "")
                            if (innerJsonStr.isBlank() || innerJsonStr == "null") continue

                            val partJson = JSONArray(innerJsonStr)
                            val mData = partJson.optJSONArray(1)
                            if (mData != null) {
                                val newCid = mData.optString(0, "")
                                val newRid = mData.optString(1, "")
                                if (newCid.isNotBlank()) cid = newCid
                                if (newRid.isNotBlank()) rid = newRid
                            }

                            val maybeCtx = partJson.optString(25, "")
                            if (maybeCtx.isNotBlank() && maybeCtx != "null") {
                                ctxTok = maybeCtx
                            }

                            val candidates = partJson.optJSONArray(4)
                            if (candidates != null && candidates.length() > 0) {
                                val cand = candidates.optJSONArray(0) ?: continue
                                val newRcid = cand.optString(0, "")
                                if (newRcid.isNotBlank()) rcid = newRcid

                                var text = cand.optJSONArray(1)?.optString(0, "").orEmpty()
                                if (text.startsWith("http://googleusercontent.com/card_content/") ||
                                    text.startsWith("https://googleusercontent.com/card_content/")
                                ) {
                                    val alt = cand.optJSONArray(22)?.optString(0, "").orEmpty()
                                    if (alt.isNotBlank()) text = alt
                                }
                                text = artifactsRegex.replace(text, "").trim()

                                val thoughts = cand.optJSONArray(37)
                                    ?.optJSONArray(0)
                                    ?.optString(0, "")
                                    .orEmpty()

                                if (thoughts.isNotBlank()) {
                                    onThought(thoughts)
                                }
                                if (text.isNotBlank()) {
                                    gotText = true
                                    onFullText(text)
                                }
                            }
                        }
                    } catch (_: Exception) {
                    }
                }
            }

            if (gotText) {
                onMeta(StreamMeta(cid = cid, rid = rid, rcid = rcid, contextToken = ctxTok))
            } else {
                onError("Gemini returned an empty response. If you're in Guest Mode, try pasting your __Secure-1PSID cookie in Settings.")
            }
        } catch (e: Exception) {
            if (currentCoroutineContext().isActive) {
                onError(e.message ?: "Network error talking to gemini.google.com")
            }
        } finally {
            conn?.disconnect()
        }
    }
}
