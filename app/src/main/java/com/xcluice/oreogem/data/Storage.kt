package com.xcluice.oreogem.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class LocalStorage(context: Context) {
    private val prefs = context.getSharedPreferences("oreogem_prefs", Context.MODE_PRIVATE)
    private val chatsFile = File(context.filesDir, "oreogem_chats.json")

    fun loadConfig(): SessionConfig {
        return SessionConfig(
            psid = prefs.getString("psid", "") ?: "",
            psidts = prefs.getString("psidts", "") ?: "",
            selectedModel = prefs.getString("selected_model", "auto") ?: "auto",
            rawCookies = prefs.getString("raw_cookies", "") ?: "",
            apiKey = prefs.getString("api_key", "") ?: ""
        )
    }

    fun saveConfig(config: SessionConfig) {
        prefs.edit()
            .putString("psid", config.psid.trim())
            .putString("psidts", config.psidts.trim())
            .putString("selected_model", config.selectedModel.trim())
            .putString("raw_cookies", config.rawCookies)
            .putString("api_key", config.apiKey)
            .apply()
    }

    fun loadMode(): String = prefs.getString("mode", "native") ?: "native"
    fun saveMode(v: String) { prefs.edit().putString("mode", v).apply() }
    fun loadTheme(): String = prefs.getString("theme", "dark") ?: "dark"
    fun saveTheme(v: String) { prefs.edit().putString("theme", v).apply() }
    fun loadName(): String = prefs.getString("display_name", "") ?: ""
    fun saveName(v: String) { prefs.edit().putString("display_name", v.trim()).apply() }

    fun loadSessions(): List<ChatSession> {
        if (!chatsFile.exists()) return emptyList()
        return try {
            val raw = chatsFile.readText()
            val arr = JSONArray(raw)
            val list = mutableListOf<ChatSession>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val msgArr = obj.optJSONArray("messages") ?: JSONArray()
                val msgs = mutableListOf<ChatMessage>()
                for (j in 0 until msgArr.length()) {
                    val m = msgArr.getJSONObject(j)
                    msgs.add(
                        ChatMessage(
                            id = m.optString("id"),
                            role = m.optString("role", "user"),
                            content = m.optString("content", ""),
                            thought = m.optString("thought", ""),
                            timestamp = m.optLong("timestamp", System.currentTimeMillis()),
                            isError = m.optBoolean("isError", false)
                        )
                    )
                }
                list.add(
                    ChatSession(
                        id = obj.optString("id"),
                        title = obj.optString("title", "New Chat"),
                        messages = msgs,
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                        cid = obj.optString("cid", ""),
                        rid = obj.optString("rid", ""),
                        rcid = obj.optString("rcid", ""),
                        contextToken = obj.optString("contextToken", "")
                    )
                )
            }
            list.sortedByDescending { it.updatedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSessions(sessions: List<ChatSession>) {
        try {
            val arr = JSONArray()
            sessions.take(40).forEach { session ->
                val obj = JSONObject().apply {
                    put("id", session.id)
                    put("title", session.title)
                    put("updatedAt", session.updatedAt)
                    put("cid", session.cid)
                    put("rid", session.rid)
                    put("rcid", session.rcid)
                    put("contextToken", session.contextToken)
                    val msgArr = JSONArray()
                    session.messages.forEach { m ->
                        msgArr.put(
                            JSONObject().apply {
                                put("id", m.id)
                                put("role", m.role)
                                put("content", m.content)
                                put("thought", m.thought)
                                put("timestamp", m.timestamp)
                                put("isError", m.isError)
                            }
                        )
                    }
                    put("messages", msgArr)
                }
                arr.put(obj)
            }
            chatsFile.writeText(arr.toString())
        } catch (_: Exception) {
        }
    }
}
