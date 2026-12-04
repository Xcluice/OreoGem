package com.xcluice.oreogem

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.oreogem.data.ChatMessage
import com.xcluice.oreogem.data.ChatSession
import com.xcluice.oreogem.data.HealthResult
import com.xcluice.oreogem.data.LocalStorage
import com.xcluice.oreogem.data.UpdateInfo
import com.xcluice.oreogem.network.ProxyClient
import com.xcluice.oreogem.network.UpdateChecker
import com.xcluice.oreogem.ui.CollapsibleThoughtCard
import com.xcluice.oreogem.ui.ForceUpdateScreen
import com.xcluice.oreogem.ui.GemLogoCanvas
import com.xcluice.oreogem.ui.ModelPickerSheet
import com.xcluice.oreogem.ui.NativeMarkdown
import com.xcluice.oreogem.ui.OreoColors
import com.xcluice.oreogem.ui.OreoGemTheme
import com.xcluice.oreogem.ui.ServerSettingsSheet
import com.xcluice.oreogem.ui.ThinkingDots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        val storage = LocalStorage(applicationContext)
        setContent {
            OreoGemTheme {
                OreoGemApp(storage = storage)
            }
        }
    }
}

@Composable
private fun OreoGemApp(storage: LocalStorage) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var config by remember { mutableStateOf(storage.loadConfig()) }
    var sessions by remember {
        val loaded = storage.loadSessions()
        mutableStateOf(if (loaded.isEmpty()) listOf(ChatSession()) else loaded)
    }
    var activeSessionId by remember { mutableStateOf(sessions.first().id) }
    var availableModels by remember { mutableStateOf(ProxyClient.defaultModels()) }
    var health by remember { mutableStateOf<HealthResult?>(null) }
    var inputText by remember { mutableStateOf("") }
    var isStreaming by remember { mutableStateOf(false) }
    var streamJob by remember { mutableStateOf<Job?>(null) }

    var showSettings by remember { mutableStateOf(false) }
    var showModelPicker by remember { mutableStateOf(false) }
    var isSettingsBusy by remember { mutableStateOf(false) }
    var cookieStatus by remember { mutableStateOf<String?>(null) }

    val activeSession = sessions.firstOrNull { it.id == activeSessionId } ?: sessions.first()
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        launch {
            updateInfo = UpdateChecker.checkForUpdate()
        }
        if (config.baseUrl.isNotBlank()) {
            launch {
                health = ProxyClient.checkHealth(config)
                availableModels = ProxyClient.fetchModels(config)
            }
        }
    }

    LaunchedEffect(activeSession.messages.size, activeSession.messages.lastOrNull()?.content?.length) {
        if (activeSession.messages.isNotEmpty()) {
            listState.animateScrollToItem(activeSession.messages.lastIndex)
        }
    }

    fun persistSessions(updated: List<ChatSession>) {
        sessions = updated
        storage.saveSessions(updated)
    }

    fun updateActiveMessages(
        newTitle: String? = null,
        transform: (List<ChatMessage>) -> List<ChatMessage>
    ) {
        val updated = sessions.map { session ->
            if (session.id == activeSession.id) {
                session.copy(
                    title = newTitle ?: session.title,
                    messages = transform(session.messages),
                    updatedAt = System.currentTimeMillis()
                )
            } else {
                session
            }
        }.sortedByDescending { it.updatedAt }
        persistSessions(updated)
    }

    fun sendPrompt(promptOverride: String? = null) {
        val text = (promptOverride ?: inputText).trim()
        if (text.isEmpty() || isStreaming) return
        if (config.baseUrl.isBlank()) {
            showSettings = true
            return
        }

        if (promptOverride == null) inputText = ""
        val historySnapshot = activeSession.messages
        val userMsg = ChatMessage(role = "user", content = text)
        val assistantMsg = ChatMessage(role = "assistant", content = "")
        val autoTitle = if (activeSession.messages.isEmpty()) text.take(36) else activeSession.title

        updateActiveMessages(newTitle = autoTitle) { it + userMsg + assistantMsg }

        isStreaming = true
        streamJob = scope.launch {
            val contentBuf = StringBuilder()
            val thoughtBuf = StringBuilder()

            ProxyClient.streamChat(
                config = config,
                chatId = activeSession.id,
                model = config.selectedModel,
                message = text,
                history = historySnapshot,
                onThought = { chunk ->
                    thoughtBuf.append(chunk)
                    val tStr = thoughtBuf.toString()
                    withContext(Dispatchers.Main) {
                        updateActiveMessages { msgs ->
                            msgs.map { m -> if (m.id == assistantMsg.id) m.copy(thought = tStr) else m }
                        }
                    }
                },
                onDelta = { chunk ->
                    contentBuf.append(chunk)
                    val cStr = contentBuf.toString()
                    withContext(Dispatchers.Main) {
                        updateActiveMessages { msgs ->
                            msgs.map { m -> if (m.id == assistantMsg.id) m.copy(content = cStr) else m }
                        }
                    }
                },
                onError = { err ->
                    withContext(Dispatchers.Main) {
                        updateActiveMessages { msgs ->
                            msgs.map { m ->
                                if (m.id == assistantMsg.id) {
                                    m.copy(content = err, isError = true)
                                } else m
                            }
                        }
                    }
                }
            )
            isStreaming = false
        }
    }

    if (updateInfo != null) {
        ForceUpdateScreen(
            updateInfo = updateInfo!!,
            onDownloadClick = {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(updateInfo!!.downloadUrl))
                context.startActivity(intent)
            }
        )
        return
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = OreoColors.Charcoal,
                drawerContentColor = OreoColors.OffWhite,
                modifier = Modifier.width(292.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            GemLogoCanvas(size = 26.dp, animate = false)
                            Text(
                                text = "OreoGem",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = OreoColors.OffWhite
                            )
                        }
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace,
                            color = OreoColors.SubtleText
                        )
                    }

                    Surface(
                        color = OreoColors.OffWhite,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val fresh = ChatSession()
                                persistSessions(listOf(fresh) + sessions)
                                activeSessionId = fresh.id
                                scope.launch { drawerState.close() }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = null,
                                tint = OreoColors.InkBlack,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "New Chat",
                                color = OreoColors.InkBlack,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    HorizontalDivider(color = OreoColors.Border)

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(sessions, key = { it.id }) { session ->
                            val selected = session.id == activeSession.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) OreoColors.Graphite else OreoColors.Charcoal)
                                    .clickable {
                                        activeSessionId = session.id
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = session.title,
                                    color = if (selected) OreoColors.OffWhite else OreoColors.Silver,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (sessions.size > 1) {
                                    IconButton(
                                        onClick = {
                                            val remaining = sessions.filter { it.id != session.id }
                                            persistSessions(remaining)
                                            if (activeSessionId == session.id) {
                                                activeSessionId = remaining.first().id
                                            }
                                        },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Delete",
                                            tint = OreoColors.SubtleText,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(OreoColors.InkBlack)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { scope.launch { drawerState.open() } }) {
                    Icon(Icons.Rounded.Menu, contentDescription = "Chats", tint = OreoColors.OffWhite)
                }

                Surface(
                    color = OreoColors.Charcoal,
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, OreoColors.Border),
                    modifier = Modifier.clickable { showModelPicker = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val dotColor = when {
                            config.baseUrl.isBlank() -> OreoColors.SubtleText
                            health?.reachable == true && health?.cookieReady == true -> OreoColors.StatusOk
                            health?.reachable == true -> OreoColors.StatusWarn
                            health != null -> OreoColors.StatusErr
                            else -> OreoColors.Muted
                        }
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = config.selectedModel,
                            color = OreoColors.OffWhite,
                            fontSize = 13.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 165.dp)
                        )
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Pick model",
                            tint = OreoColors.Muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Server Settings", tint = OreoColors.OffWhite)
                }
            }

            HorizontalDivider(color = OreoColors.Border)

            // Main chat area
            if (activeSession.messages.isEmpty()) {
                EmptyChatState(
                    isConfigured = config.baseUrl.isNotBlank(),
                    onOpenSettings = { showSettings = true },
                    onQuickPrompt = { sendPrompt(it) },
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(activeSession.messages, key = { it.id }) { msg ->
                        AnimatedVisibility(
                            visible = true,
                            enter = fadeIn() + slideInVertically { it / 6 }
                        ) {
                            ChatBubble(
                                message = msg,
                                isStreamingThis = isStreaming && msg.id == activeSession.messages.lastOrNull()?.id
                            )
                        }
                    }
                }
            }

            // Bottom composer
            Surface(
                color = OreoColors.Charcoal,
                border = BorderStroke(1.dp, OreoColors.Border),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = if (config.baseUrl.isBlank()) "Connect proxy in settings..." else "Ask Gemini...",
                                color = OreoColors.SubtleText,
                                fontSize = 15.sp
                            )
                        },
                        maxLines = 5,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = OreoColors.Border,
                            unfocusedBorderColor = OreoColors.Border,
                            focusedTextColor = OreoColors.OffWhite,
                            unfocusedTextColor = OreoColors.OffWhite,
                            cursorColor = OreoColors.OffWhite,
                            focusedContainerColor = OreoColors.InkBlack,
                            unfocusedContainerColor = OreoColors.InkBlack
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    )

                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(
                                if (isStreaming || inputText.isNotBlank()) OreoColors.OffWhite else OreoColors.Graphite
                            )
                            .clickable {
                                if (isStreaming) {
                                    streamJob?.cancel()
                                    isStreaming = false
                                } else {
                                    sendPrompt()
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isStreaming) Icons.Rounded.Close else Icons.AutoMirrored.Rounded.Send,
                            contentDescription = if (isStreaming) "Stop" else "Send",
                            tint = if (isStreaming || inputText.isNotBlank()) OreoColors.InkBlack else OreoColors.Muted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }

    if (showSettings) {
        ServerSettingsSheet(
            config = config,
            health = health,
            isBusy = isSettingsBusy,
            cookieStatus = cookieStatus,
            onDismiss = { showSettings = false },
            onSaveAndTest = { newUrl, newToken ->
                val updated = config.copy(baseUrl = newUrl.trim().trimEnd('/'), accessToken = newToken.trim())
                config = updated
                storage.saveConfig(updated)
                isSettingsBusy = true
                scope.launch {
                    health = ProxyClient.checkHealth(updated)
                    availableModels = ProxyClient.fetchModels(updated)
                    isSettingsBusy = false
                }
            },
            onSyncCookies = { newUrl, newToken, psid, psidts ->
                val updated = config.copy(baseUrl = newUrl.trim().trimEnd('/'), accessToken = newToken.trim())
                config = updated
                storage.saveConfig(updated)
                isSettingsBusy = true
                cookieStatus = null
                scope.launch {
                    val (ok, msg) = ProxyClient.syncCookies(updated, psid, psidts)
                    cookieStatus = if (ok) "✓ $msg" else "✕ $msg"
                    health = ProxyClient.checkHealth(updated)
                    isSettingsBusy = false
                }
            }
        )
    }

    if (showModelPicker) {
        ModelPickerSheet(
            models = availableModels,
            selectedModel = config.selectedModel,
            onSelect = { model ->
                val updated = config.copy(selectedModel = model)
                config = updated
                storage.saveConfig(updated)
                showModelPicker = false
            },
            onDismiss = { showModelPicker = false }
        )
    }
}

@Composable
private fun EmptyChatState(
    isConfigured: Boolean,
    onOpenSettings: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val starters = listOf(
        "Explain Kotlin coroutines simply",
        "Summarize a topic in 5 bullet points",
        "Help me debug an Android 8 crash"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GemLogoCanvas(size = 64.dp, animate = true)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "OreoGem",
            color = OreoColors.OffWhite,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Native Gemini for Android 8.0 Oreo — zero WebView, zero API key.",
            color = OreoColors.Muted,
            fontSize = 13.sp
        )
        Spacer(modifier = Modifier.height(24.dp))

        if (!isConfigured) {
            Surface(
                color = OreoColors.OffWhite,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.clickable(onClick = onOpenSettings)
            ) {
                Text(
                    text = "Connect Proxy Server",
                    color = OreoColors.InkBlack,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                )
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                starters.forEach { prompt ->
                    Surface(
                        color = OreoColors.Charcoal,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, OreoColors.Border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onQuickPrompt(prompt) }
                    ) {
                        Text(
                            text = prompt,
                            color = OreoColors.Silver,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    isStreamingThis: Boolean
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(message.id) { mutableStateOf(false) }

    if (message.role == "user") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                color = OreoColors.Graphite,
                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                border = BorderStroke(1.dp, OreoColors.Border),
                modifier = Modifier.widthIn(max = 300.dp)
            ) {
                Text(
                    text = message.content,
                    color = OreoColors.OffWhite,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GemLogoCanvas(size = 18.dp, animate = isStreamingThis)
                Text(
                    text = "Gemini",
                    color = OreoColors.Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (message.thought.isNotBlank()) {
                CollapsibleThoughtCard(thought = message.thought)
            }

            if (message.content.isBlank() && isStreamingThis) {
                ThinkingDots()
            } else if (message.isError) {
                Surface(
                    color = OreoColors.Charcoal,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, OreoColors.StatusErr.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = message.content,
                        color = OreoColors.StatusErr,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                NativeMarkdown(text = message.content)
                if (!isStreamingThis && message.content.isNotBlank()) {
                    Text(
                        text = if (copied) "Copied" else "Copy reply",
                        color = if (copied) OreoColors.StatusOk else OreoColors.SubtleText,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable {
                                clipboard.setText(AnnotatedString(message.content))
                                copied = true
                            }
                            .padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}
