@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.xcluice.oreogem.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.oreogem.BuildConfig
import com.xcluice.oreogem.data.ChatMessage
import com.xcluice.oreogem.network.GeminiDirectClient
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun modelLabel(id: String) = when (id) {
    "gemini-flash" -> "Fast"
    "gemini-pro" -> "Pro"
    "gemini-flash-lite" -> "Lite"
    else -> "Auto"
}

private fun modelDesc(id: String) = when (id) {
    "gemini-flash" -> "Answers quickly"
    "gemini-pro" -> "Best for complex questions (needs sign-in)"
    "gemini-flash-lite" -> "Lightest and lowest latency (needs sign-in)"
    else -> "Picks the best model for your session"
}

@Composable
fun IconBtn(
    onClick: () -> Unit,
    box: Dp = 40.dp,
    bg: Color = Color.Transparent,
    content: @Composable () -> Unit
) {
    Box(
        Modifier
            .size(box)
            .clip(CircleShape)
            .background(bg)
            .pressable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun TextBox(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier
) {
    val p = LocalP.current
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = p.text, fontSize = 15.sp),
        cursorBrush = SolidColor(p.text),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(p.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(hint, color = p.dim, fontSize = 15.sp)
                inner()
            }
        }
    )
}

// ───────────────────────────── App root ─────────────────────────────

@Composable
fun OreoApp(state: AppState) {
    val dark = when (state.themeMode) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    val p = if (dark) DarkP else LightP
    val ctx = LocalContext.current
    val act = ctx as ComponentActivity
    LaunchedEffect(dark) {
        val style = if (dark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        }
        act.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    CompositionLocalProvider(LocalP provides p) {
        val drawer = rememberDrawerState(DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        var showSettings by remember { mutableStateOf(false) }
        var showModels by remember { mutableStateOf(false) }
        var showSignIn by remember { mutableStateOf(false) }
        var splash by remember { mutableStateOf(true) }
        var input by remember { mutableStateOf("") }
        var updateDismissed by remember { mutableStateOf(false) }

        LaunchedEffect(Unit) {
            delay(1500)
            splash = false
        }

        val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val t = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (r.resultCode == Activity.RESULT_OK && !t.isNullOrBlank()) {
                input = (input + " " + t).trim()
            }
        }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) {
                try {
                    val txt = ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                    if (txt.isNotBlank()) input = (input + "\n\n" + txt.take(20000)).trim()
                } catch (_: Exception) {
                    Toast.makeText(ctx, "Couldn't read that file", Toast.LENGTH_SHORT).show()
                }
            }
        }
        fun startVoice() {
            try {
                voice.launch(
                    Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                )
            } catch (_: Exception) {
                Toast.makeText(ctx, "No voice input service on this phone", Toast.LENGTH_SHORT).show()
            }
        }

        BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }
        BackHandler(enabled = state.activeId != null && !drawer.isOpen && !showSettings) { state.newChat() }

        Box(Modifier.fillMaxSize().background(p.bg)) {
            if (state.mode == "web") {
                GeminiWeb(
                    active = !showSettings && !showSignIn,
                    onSettings = { showSettings = true }
                )
            } else ModalNavigationDrawer(
                drawerState = drawer,
                drawerContent = {
                    DrawerContent(
                        state = state,
                        onClose = { scope.launch { drawer.close() } },
                        onSettings = {
                            scope.launch { drawer.close() }
                            showSettings = true
                        }
                    )
                }
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(p.bg)
                        .statusBarsPadding()
                        .imePadding()
                ) {
                    TopBar(
                        state = state,
                        onMenu = { scope.launch { drawer.open() } },
                        onModel = { showModels = true },
                        onNew = { state.newChat() },
                        onAvatar = { showSettings = true }
                    )
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        Crossfade(targetState = state.activeId == null, animationSpec = tween(320), label = "screen") { home ->
                            if (home) {
                                Home(state = state, onPick = { input = it }, onSignIn = { showSettings = true })
                            } else {
                                Chat(state = state)
                            }
                        }
                    }
                    PromptBar(
                        input = input,
                        onInput = { input = it },
                        streaming = state.streaming,
                        model = modelLabel(state.config.selectedModel),
                        onModel = { showModels = true },
                        onPlus = {
                            try {
                                picker.launch(arrayOf("text/*", "application/json", "application/xml"))
                            } catch (_: Exception) {
                            }
                        },
                        onSend = {
                            val t = input
                            input = ""
                            state.send(t)
                        },
                        onStop = { state.stop() },
                        onMic = { startVoice() }
                    )
                }
            }

            AnimatedVisibility(
                visible = showSettings,
                enter = slideInVertically(tween(380)) { it / 3 } + fadeIn(tween(380)),
                exit = slideOutVertically(tween(300)) { it / 3 } + fadeOut(tween(300))
            ) {
                SettingsScreen(
                    state = state,
                    onBack = { showSettings = false },
                    onSignIn = {
                        showSettings = false
                        showSignIn = true
                    }
                )
            }

            AnimatedVisibility(
                visible = showSignIn,
                enter = slideInVertically(tween(380)) { it / 3 } + fadeIn(tween(380)),
                exit = slideOutVertically(tween(300)) { it / 3 } + fadeOut(tween(300))
            ) {
                SignInScreen(
                    onClose = { showSignIn = false },
                    onCookies = { a, b, raw ->
                        showSignIn = false
                        state.signIn(a, b, raw)
                    }
                )
            }

            if (showModels) {
                ModelSheet(state = state, onDismiss = { showModels = false })
            }

            val upd = state.update
            AnimatedVisibility(
                visible = upd != null && !updateDismissed,
                enter = fadeIn(tween(300)),
                exit = fadeOut(tween(200))
            ) {
                if (upd != null) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .pressable { },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            Modifier
                                .padding(28.dp)
                                .clip(RoundedCornerShape(28.dp))
                                .background(p.surface)
                                .padding(24.dp)
                        ) {
                            Text("Update available", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(6.dp))
                            Text("v${upd.currentVersion}  →  v${upd.latestVersion}", color = p.dim, fontSize = 14.sp)
                            Spacer(Modifier.height(12.dp))
                            Text(
                                upd.releaseNotes, color = p.text, fontSize = 14.sp, lineHeight = 20.sp,
                                maxLines = 7, overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(20.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                Box(
                                    Modifier
                                        .pressable { updateDismissed = true }
                                        .padding(horizontal = 16.dp, vertical = 12.dp)
                                ) { Text("Later", color = p.dim, fontSize = 15.sp) }
                                Spacer(Modifier.width(8.dp))
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(p.text)
                                        .pressable {
                                            try {
                                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(upd.downloadUrl)))
                                            } catch (_: Exception) {
                                            }
                                        }
                                        .padding(horizontal = 20.dp, vertical = 12.dp)
                                ) { Text("Update", color = p.bg, fontSize = 15.sp, fontWeight = FontWeight.Medium) }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = splash,
                enter = fadeIn(),
                exit = fadeOut(tween(520)) + scaleOut(tween(520), targetScale = 1.12f)
            ) {
                Box(Modifier.fillMaxSize().background(p.bg), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Gem(96.dp, spinning = true)
                        Spacer(Modifier.height(20.dp))
                        Stagger(2) {
                            Text("OreoGem", color = p.text, fontSize = 26.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────────── Top bar ─────────────────────────────

@Composable
fun TopBar(
    state: AppState,
    onMenu: () -> Unit,
    onModel: () -> Unit,
    onNew: () -> Unit,
    onAvatar: () -> Unit
) {
    val p = LocalP.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconBtn(onClick = onMenu) { Icon(Icons.Filled.Menu, "Menu", tint = p.text) }
        Row(
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .pressable(onClick = onModel)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("OreoGem", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.width(2.dp))
            Icon(Icons.Filled.KeyboardArrowDown, "Model", tint = p.dim, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.weight(1f))
        AnimatedVisibility(visible = state.activeId != null, enter = fadeIn(), exit = fadeOut()) {
            IconBtn(onClick = onNew) { Icon(Icons.Filled.Create, "New chat", tint = p.text, modifier = Modifier.size(22.dp)) }
        }
        Spacer(Modifier.width(4.dp))
        IconBtn(onClick = onAvatar, box = 36.dp, bg = p.high) {
            Text(
                (state.userName.firstOrNull() ?: 'O').uppercaseChar().toString(),
                color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.width(4.dp))
    }
}

// ───────────────────────────── Home ─────────────────────────────

private val chips = listOf(
    "Help me learn" to "Explain in simple words: ",
    "Write" to "Write a short story about ",
    "Code" to "Write Kotlin code to ",
    "Boost my day" to "Give me a motivating quote and one small task for today"
)

@Composable
fun Home(state: AppState, onPick: (String) -> Unit, onSignIn: () -> Unit) {
    val p = LocalP.current
    val t = rememberInfiniteTransition(label = "greet")
    val sh by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Reverse),
        label = "shimmer"
    )
    val brush = Brush.linearGradient(
        colors = listOf(p.text, p.dim, p.text),
        start = Offset(sh * 500f, 0f),
        end = Offset(sh * 500f + 700f, 260f),
        tileMode = TileMode.Mirror
    )
    val name = state.userName
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Spacer(Modifier.weight(0.2f))
        Stagger(0) { Gem(46.dp) }
        Spacer(Modifier.height(16.dp))
        Stagger(1) {
            Text(
                if (name.isBlank()) "Hello there" else "Hello, $name",
                style = TextStyle(brush = brush, fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.Medium)
            )
        }
        Stagger(2) {
            Text(
                "How can I help you today?",
                color = p.dim, fontSize = 38.sp, lineHeight = 44.sp, fontWeight = FontWeight.Medium
            )
        }
        Spacer(Modifier.weight(1f))
        if (!state.config.hasCookies && state.config.apiKey.isBlank()) {
            Stagger(3) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(p.text)
                        .pressable(onClick = onSignIn)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Connect Gemini", color = p.bg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(chips) { i, c ->
                Stagger(3 + i) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(p.surface)
                            .pressable { onPick(c.second) }
                            .padding(horizontal = 18.dp, vertical = 13.dp)
                    ) { Text(c.first, color = p.text, fontSize = 14.sp) }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

// ───────────────────────────── Chat ─────────────────────────────

@Composable
fun Chat(state: AppState) {
    val s = state.active ?: return
    val list = rememberLazyListState()
    val firstCount = remember(s.id) { s.messages.size }
    val lastLen = s.messages.lastOrNull()?.content?.length ?: 0
    LaunchedEffect(s.id, s.messages.size, lastLen) {
        if (s.messages.isNotEmpty()) list.scrollToItem(s.messages.lastIndex, 100000)
    }
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        itemsIndexed(s.messages, key = { _, m -> m.id }) { idx, m ->
            val isLast = idx == s.messages.lastIndex
            val body: @Composable () -> Unit = {
                if (m.role == "user") {
                    UserBubble(m)
                } else {
                    AssistantMsg(m, isLast = isLast, streaming = state.streaming && isLast, onRegen = { state.regenerate() })
                }
            }
            if (idx >= firstCount) Stagger(0) { body() } else body()
        }
    }
}

@Composable
fun UserBubble(m: ChatMessage) {
    val p = LocalP.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Box(
            Modifier
                .widthIn(max = 310.dp)
                .clip(RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp))
                .background(p.high)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) { Text(m.content, color = p.text, fontSize = 16.sp, lineHeight = 24.sp) }
    }
}

@Composable
fun AssistantMsg(m: ChatMessage, isLast: Boolean, streaming: Boolean, onRegen: () -> Unit) {
    val p = LocalP.current
    Row(Modifier.fillMaxWidth()) {
        Gem(26.dp, spinning = streaming, modifier = Modifier.padding(top = 2.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (m.thought.isNotBlank()) {
                ThoughtBlock(m.thought, working = streaming && m.content.isBlank())
                Spacer(Modifier.height(10.dp))
            }
            when {
                m.content.isBlank() && streaming -> ShimmerLines()
                m.isError -> Text(m.content, color = p.dim, fontSize = 15.sp, lineHeight = 22.sp)
                else -> Markdown(m.content)
            }
            if (!streaming && m.content.isNotBlank() && !m.isError) {
                Spacer(Modifier.height(6.dp))
                Actions(m, isLast, onRegen)
            } else if (!streaming && m.isError && isLast) {
                Spacer(Modifier.height(6.dp))
                Row { IconBtn(onClick = onRegen, box = 36.dp) { Icon(Icons.Filled.Refresh, "Retry", tint = p.dim, modifier = Modifier.size(20.dp)) } }
            }
        }
    }
}

@Composable
fun ThoughtBlock(text: String, working: Boolean) {
    val p = LocalP.current
    var open by remember { mutableStateOf(false) }
    val rot by animateFloatAsState(if (open) 180f else 0f, tween(260), label = "chev")
    Column {
        Row(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .pressable { open = !open }
                .padding(vertical = 4.dp, horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (working) "Thinking…" else "Show thinking", color = p.dim, fontSize = 14.sp)
            Icon(
                Icons.Filled.KeyboardArrowDown, null, tint = p.dim,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = rot }
            )
        }
        AnimatedVisibility(open, enter = expandVertically(tween(260)) + fadeIn(), exit = shrinkVertically(tween(220)) + fadeOut()) {
            Text(
                text, color = p.dim, fontSize = 13.sp, lineHeight = 19.sp,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp)
            )
        }
    }
}

@Composable
fun ShimmerLines() {
    val p = LocalP.current
    val t = rememberInfiniteTransition(label = "shim")
    val x by t.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "shimX"
    )
    val brush = Brush.linearGradient(
        colors = listOf(p.high, p.dim.copy(alpha = 0.55f), p.high),
        start = Offset(x, 0f),
        end = Offset(x + 300f, 40f)
    )
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
        listOf(1f, 0.82f, 0.5f).forEach { f ->
            Box(
                Modifier
                    .fillMaxWidth(f)
                    .height(14.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(brush)
            )
        }
    }
}

@Composable
fun Actions(m: ChatMessage, isLast: Boolean, onRegen: () -> Unit) {
    val p = LocalP.current
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    var vote by remember(m.id) { mutableIntStateOf(0) }
    var copied by remember(m.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBtn(onClick = { vote = if (vote == 1) 0 else 1 }, box = 36.dp) {
            Icon(
                Icons.Filled.ThumbUp, "Good", modifier = Modifier.size(19.dp),
                tint = if (vote == 1) p.text else p.dim
            )
        }
        IconBtn(onClick = { vote = if (vote == -1) 0 else -1 }, box = 36.dp) {
            Icon(
                Icons.Filled.ThumbUp, "Bad",
                modifier = Modifier.size(19.dp).graphicsLayer { rotationZ = 180f },
                tint = if (vote == -1) p.text else p.dim
            )
        }
        if (isLast) {
            IconBtn(onClick = onRegen, box = 36.dp) {
                Icon(Icons.Filled.Refresh, "Regenerate", tint = p.dim, modifier = Modifier.size(20.dp))
            }
        }
        IconBtn(
            onClick = {
                try {
                    ctx.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, m.content),
                            null
                        )
                    )
                } catch (_: Exception) {
                }
            },
            box = 36.dp
        ) { Icon(Icons.Filled.Share, "Share", tint = p.dim, modifier = Modifier.size(19.dp)) }
        IconBtn(
            onClick = {
                clip.setText(AnnotatedString(m.content))
                copied = true
            },
            box = 36.dp
        ) {
            Crossfade(copied, label = "copy") { c ->
                if (c) Icon(Icons.Filled.Check, "Copied", tint = p.text, modifier = Modifier.size(19.dp))
                else CopyIcon(p.dim, 20.dp)
            }
        }
    }
}

// ───────────────────────────── Prompt bar ─────────────────────────────

@Composable
fun PromptBar(
    input: String,
    onInput: (String) -> Unit,
    streaming: Boolean,
    model: String,
    onModel: () -> Unit,
    onPlus: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onMic: () -> Unit
) {
    val p = LocalP.current
    Column(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(30.dp))
            .background(p.surface)
            .padding(start = 20.dp, end = 10.dp, top = 16.dp, bottom = 8.dp)
    ) {
        BasicTextField(
            value = input,
            onValueChange = onInput,
            maxLines = 6,
            textStyle = TextStyle(color = p.text, fontSize = 17.sp, lineHeight = 24.sp),
            cursorBrush = SolidColor(p.text),
            modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
            decorationBox = { inner ->
                Box {
                    if (input.isEmpty()) Text("Ask OreoGem", color = p.dim, fontSize = 17.sp)
                    inner()
                }
            }
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBtn(onClick = onPlus, box = 40.dp) { Icon(Icons.Filled.Add, "Attach", tint = p.text) }
            Spacer(Modifier.width(4.dp))
            Row(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(p.high)
                    .pressable(onClick = onModel)
                    .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(model, color = p.text, fontSize = 14.sp)
                Icon(Icons.Filled.KeyboardArrowDown, null, tint = p.dim, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.weight(1f))
            val mode = when {
                streaming -> 2
                input.isNotBlank() -> 1
                else -> 0
            }
            Crossfade(targetState = mode, animationSpec = tween(220), label = "trail") { m ->
                when (m) {
                    2 -> IconBtn(onClick = onStop, box = 44.dp, bg = p.text) { StopIcon(p.bg, 20.dp) }
                    1 -> IconBtn(onClick = onSend, box = 44.dp, bg = p.text) {
                        Icon(Icons.Filled.Send, "Send", tint = p.bg, modifier = Modifier.size(20.dp))
                    }
                    else -> IconBtn(onClick = onMic, box = 44.dp) { MicIcon(p.text, 24.dp) }
                }
            }
        }
    }
}

// ───────────────────────────── Drawer ─────────────────────────────

@Composable
fun DrawerContent(state: AppState, onClose: () -> Unit, onSettings: () -> Unit) {
    val p = LocalP.current
    var q by remember { mutableStateOf("") }
    val shown = state.sessions.filter { q.isBlank() || it.title.contains(q, ignoreCase = true) }
    ModalDrawerSheet(
        drawerContainerColor = p.bg,
        drawerContentColor = p.text,
        drawerShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp),
        windowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier.widthIn(max = 330.dp)
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Row(Modifier.padding(start = 4.dp, top = 6.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Gem(30.dp)
                Spacer(Modifier.width(12.dp))
                Text("OreoGem", color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Medium)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(p.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Search, null, tint = p.dim, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = q,
                    onValueChange = { q = it },
                    singleLine = true,
                    textStyle = TextStyle(color = p.text, fontSize = 15.sp),
                    cursorBrush = SolidColor(p.text),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box {
                            if (q.isEmpty()) Text("Search chats", color = p.dim, fontSize = 15.sp)
                            inner()
                        }
                    }
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .pressable {
                        state.newChat()
                        onClose()
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Create, null, tint = p.text, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Text("New chat", color = p.text, fontSize = 16.sp)
            }
            Spacer(Modifier.height(14.dp))
            Text("Recent", color = p.dim, fontSize = 13.sp, modifier = Modifier.padding(start = 16.dp, bottom = 6.dp))
            LazyColumn(Modifier.weight(1f)) {
                if (shown.isEmpty()) {
                    item {
                        Text(
                            if (q.isBlank()) "No chats yet" else "No matches",
                            color = p.dim, fontSize = 14.sp,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                items(shown, key = { it.id }) { s ->
                    val sel = s.id == state.activeId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (sel) p.high else Color.Transparent)
                            .pressable {
                                state.open(s.id)
                                onClose()
                            }
                            .padding(start = 16.dp, top = 2.dp, bottom = 2.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            s.title, color = p.text, fontSize = 15.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                        )
                        IconBtn(onClick = { state.delete(s.id) }, box = 40.dp) {
                            Icon(Icons.Filled.Delete, "Delete", tint = p.dim, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .pressable(onClick = onSettings)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Settings, null, tint = p.text, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(14.dp))
                Text("Settings", color = p.text, fontSize = 16.sp)
            }
        }
    }
}

// ───────────────────────────── Model sheet ─────────────────────────────

@Composable
fun ModelSheet(state: AppState, onDismiss: () -> Unit) {
    val p = LocalP.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = p.surface,
        contentColor = p.text
    ) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp)) {
            Text("Choose a model", color = p.text, fontSize = 20.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(14.dp))
            GeminiDirectClient.models.forEach { m ->
                val sel = state.config.selectedModel == m.id
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (sel) p.high else Color.Transparent)
                        .pressable {
                            state.setModel(m.id)
                            onDismiss()
                        }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(modelLabel(m.id), color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                        Text(modelDesc(m.id), color = p.dim, fontSize = 13.sp)
                    }
                    if (sel) Icon(Icons.Filled.Check, null, tint = p.text, modifier = Modifier.size(22.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                if (state.config.apiKey.isNotBlank() || state.config.hasCookies) "All models available."
                else "Add a free Gemini API key in Settings to chat.",
                color = p.dim, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}

// ───────────────────────────── Settings ─────────────────────────────

@Composable
fun SettingsScreen(state: AppState, onBack: () -> Unit, onSignIn: () -> Unit) {
    val p = LocalP.current
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(state.userName) }
    var apiKey by remember { mutableStateOf(state.config.apiKey) }
    Column(
        Modifier
            .fillMaxSize()
            .background(p.bg)
            .pressable { }
            .statusBarsPadding()
            .imePadding()
    ) {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBtn(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back", tint = p.text) }
            Spacer(Modifier.width(6.dp))
            Text("Settings", color = p.text, fontSize = 22.sp, fontWeight = FontWeight.Medium)
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Stagger(0) { SectionTitle("Interface") }
            Stagger(0) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(p.surface)
                        .padding(4.dp)
                ) {
                    listOf("web" to "Real Gemini", "native" to "Native").forEach { (id, label) ->
                        val sel = state.mode == id
                        val bg by animateColorAsState(if (sel) p.text else Color.Transparent, tween(240), label = "mode")
                        val fg by animateColorAsState(if (sel) p.bg else p.dim, tween(240), label = "modefg")
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(bg)
                                .pressable { state.changeMode(id) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Real Gemini loads the actual Gemini site. If it looks broken, update Android System WebView in Play Store.",
                color = p.dim, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 4.dp)
            )
            Spacer(Modifier.height(22.dp))
            Stagger(0) { SectionTitle("Appearance") }
            Stagger(1) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(p.surface)
                        .padding(4.dp)
                ) {
                    listOf("dark" to "Dark", "light" to "Light", "system" to "System").forEach { (id, label) ->
                        val sel = state.themeMode == id
                        val bg by animateColorAsState(if (sel) p.text else Color.Transparent, tween(240), label = "seg")
                        val fg by animateColorAsState(if (sel) p.bg else p.dim, tween(240), label = "segfg")
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .background(bg)
                                .pressable { state.setTheme(id) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium) }
                    }
                }
            }
            Spacer(Modifier.height(22.dp))
            Stagger(2) { SectionTitle("Your name") }
            Stagger(2) { TextBox(name, { name = it }, "Shown in the greeting") }
            Spacer(Modifier.height(22.dp))
            Stagger(3) { SectionTitle("Gemini API key") }
            Stagger(3) { TextBox(apiKey, { apiKey = it }, "Paste your key (starts with AIza)") }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(p.high)
                        .pressable {
                            try {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
                            } catch (_: Exception) {
                            }
                        }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) { Text("Get a free key", color = p.text, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                Spacer(Modifier.width(12.dp))
                Text(
                    "Free from Google AI Studio. Light on battery and works on any phone.",
                    color = p.dim, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(22.dp))
            Stagger(3) { SectionTitle("Google sign-in (experimental)") }
            Stagger(3) {
                Text(
                    state.status?.message ?: "Connecting…",
                    color = p.dim, fontSize = 13.sp, lineHeight = 18.sp,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            Stagger(4) {
                val signed = state.config.hasCookies
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(26.dp))
                        .background(if (signed) p.surface else p.text)
                        .pressable { if (signed) state.signOut() else onSignIn() }
                        .padding(vertical = 15.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        if (signed) "Sign out" else "Sign in with Google",
                        color = if (signed) p.text else p.bg,
                        fontSize = 16.sp, fontWeight = FontWeight.Medium
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Signing in unlocks Fast, Pro and Lite models. You sign in on Google's own page, so OreoGem never sees your password.",
                color = p.dim, fontSize = 12.sp, lineHeight = 17.sp
            )
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(p.high)
                    .pressable {
                        state.saveName(name)
                        state.saveApiKey(apiKey)
                        onBack()
                    }
                    .padding(vertical = 15.dp),
                contentAlignment = Alignment.Center
            ) { Text("Save", color = p.text, fontSize = 16.sp, fontWeight = FontWeight.Medium) }
            Spacer(Modifier.height(28.dp))
            SectionTitle("About")
            Text(
                "OreoGem ${BuildConfig.VERSION_NAME}\nNative Kotlin · no WebView · built for Android 8+",
                color = p.dim, fontSize = 13.sp, lineHeight = 19.sp
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SectionTitle(t: String) {
    val p = LocalP.current
    Text(t, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(bottom = 10.dp, start = 4.dp))
}
