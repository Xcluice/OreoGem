package com.xcluice.oreogem.ui

import android.webkit.CookieManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.xcluice.oreogem.data.ChatMessage
import com.xcluice.oreogem.data.ChatSession
import com.xcluice.oreogem.data.LocalStorage
import com.xcluice.oreogem.data.SessionConfig
import com.xcluice.oreogem.data.SessionStatus
import com.xcluice.oreogem.data.UpdateInfo
import com.xcluice.oreogem.network.GeminiApiClient
import com.xcluice.oreogem.network.GeminiDirectClient
import com.xcluice.oreogem.network.UpdateChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppState(
    private val storage: LocalStorage,
    private val scope: CoroutineScope
) {
    var sessions by mutableStateOf(storage.loadSessions())
    var activeId by mutableStateOf<String?>(null)
    var config by mutableStateOf(storage.loadConfig())
    var themeMode by mutableStateOf(storage.loadTheme())
    var mode by mutableStateOf(storage.loadMode())
    var userName by mutableStateOf(storage.loadName())
    var streaming by mutableStateOf(false)
    var status by mutableStateOf<SessionStatus?>(null)
    var update by mutableStateOf<UpdateInfo?>(null)

    private var job: Job? = null

    val active: ChatSession? get() = sessions.firstOrNull { it.id == activeId }

    fun boot() {
        scope.launch { status = GeminiDirectClient.initSession(config) }
        scope.launch { update = UpdateChecker.checkForUpdate() }
    }

    private fun mutate(id: String, f: (ChatSession) -> ChatSession) {
        sessions = sessions.map { if (it.id == id) f(it) else it }
    }

    private fun setMsg(sid: String, mid: String, f: (ChatMessage) -> ChatMessage) {
        mutate(sid) { s ->
            s.copy(
                messages = s.messages.map { if (it.id == mid) f(it) else it },
                updatedAt = System.currentTimeMillis()
            )
        }
    }

    private fun persist() = storage.saveSessions(sessions)

    fun newChat() {
        if (streaming) stop()
        activeId = null
    }

    fun open(id: String) {
        if (streaming) stop()
        activeId = id
    }

    fun delete(id: String) {
        if (activeId == id) {
            stop()
            activeId = null
        }
        sessions = sessions.filterNot { it.id == id }
        persist()
    }

    fun send(text: String) {
        val prompt = text.trim()
        if (prompt.isEmpty() || streaming) return
        var s = active
        if (s == null) {
            s = ChatSession(title = prompt.replace('\n', ' ').take(40))
            sessions = listOf(s) + sessions
            activeId = s.id
        }
        val ai = ChatMessage(role = "assistant", content = "")
        mutate(s.id) {
            it.copy(
                messages = it.messages + ChatMessage(role = "user", content = prompt) + ai,
                updatedAt = System.currentTimeMillis()
            )
        }
        run(s.id, ai.id, prompt)
    }

    fun regenerate() {
        val s = active ?: return
        if (streaming) return
        val lastUser = s.messages.lastOrNull { it.role == "user" } ?: return
        val ai = ChatMessage(role = "assistant", content = "")
        mutate(s.id) {
            val trimmed = if (it.messages.lastOrNull()?.role == "assistant") it.messages.dropLast(1) else it.messages
            it.copy(messages = trimmed + ai)
        }
        run(s.id, ai.id, lastUser.content)
    }

    private fun run(sid: String, aiId: String, prompt: String) {
        streaming = true
        job = scope.launch {
            val session = sessions.first { it.id == sid }
            val cfg = config
            try {
                if (cfg.apiKey.isNotBlank()) {
                    val history = mutableListOf<Pair<String, String>>()
                    session.messages
                        .filter { it.id != aiId && !it.isError && it.content.isNotBlank() }
                        .takeLast(30)
                        .forEach { m ->
                            val last = history.lastOrNull()
                            if (last != null && last.first == m.role) {
                                history[history.lastIndex] = last.first to (last.second + "\n\n" + m.content)
                            } else {
                                history.add(m.role to m.content)
                            }
                        }
                    GeminiApiClient.stream(
                        apiKey = cfg.apiKey,
                        modelId = cfg.selectedModel,
                        history = history,
                        onFullText = { t -> withContext(Dispatchers.Main) { setMsg(sid, aiId) { it.copy(content = t) } } },
                        onError = { e -> withContext(Dispatchers.Main) { setMsg(sid, aiId) { it.copy(content = e, isError = true) } } }
                    )
                } else if (cfg.hasCookies) {
                    GeminiDirectClient.streamMessage(
                        config = cfg,
                        session = session,
                        prompt = prompt,
                        onThought = { t -> withContext(Dispatchers.Main) { setMsg(sid, aiId) { it.copy(thought = t) } } },
                        onFullText = { t -> withContext(Dispatchers.Main) { setMsg(sid, aiId) { it.copy(content = t) } } },
                        onMeta = { m ->
                            withContext(Dispatchers.Main) {
                                mutate(sid) {
                                    it.copy(cid = m.cid, rid = m.rid, rcid = m.rcid, contextToken = m.contextToken)
                                }
                            }
                        },
                        onError = { e ->
                            withContext(Dispatchers.Main) {
                                setMsg(sid, aiId) { it.copy(content = e, isError = true) }
                            }
                        }
                    )
                } else {
                    setMsg(sid, aiId) {
                        it.copy(content = "Add your free Gemini API key in Settings to start chatting.", isError = true)
                    }
                }
            } finally {
                streaming = false
                persist()
            }
        }
    }

    fun stop() {
        job?.cancel()
        streaming = false
        val s = active
        if (s != null) {
            val last = s.messages.lastOrNull()
            if (last != null && last.role == "assistant" && last.content.isBlank()) {
                setMsg(s.id, last.id) { it.copy(content = "Stopped.", isError = true) }
            }
        }
        persist()
    }

    fun changeMode(m: String) {
        mode = m
        storage.saveMode(m)
    }

    fun setTheme(mode: String) {
        themeMode = mode
        storage.saveTheme(mode)
    }

    fun saveName(name: String) {
        userName = name.trim()
        storage.saveName(userName)
    }

    fun signIn(psid: String, psidts: String, raw: String) {
        config = config.copy(psid = psid.trim(), psidts = psidts.trim(), rawCookies = raw)
        storage.saveConfig(config)
        scope.launch { status = GeminiDirectClient.initSession(config, force = true) }
    }

    fun signOut() {
        try {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        } catch (_: Exception) {
        }
        config = config.copy(psid = "", psidts = "", rawCookies = "", selectedModel = "auto")
        storage.saveConfig(config)
        scope.launch { status = GeminiDirectClient.initSession(config, force = true) }
    }

    fun saveApiKey(key: String) {
        config = config.copy(apiKey = key.trim())
        storage.saveConfig(config)
    }

    fun setModel(id: String) {
        config = config.copy(selectedModel = id)
        storage.saveConfig(config)
    }
}
