package com.xcluice.oreogem.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xcluice.oreogem.data.SessionConfig
import com.xcluice.oreogem.data.SessionStatus
import com.xcluice.oreogem.data.UpdateInfo
import com.xcluice.oreogem.network.GeminiDirectClient

@Composable
fun GemLogoCanvas(
    size: Dp = 44.dp,
    animate: Boolean = true
) {
    val transition = rememberInfiniteTransition(label = "gem_breath")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val scale = if (animate) pulse else 1f

    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = (minOf(w, h) * 0.44f) * scale

        val ring = Path().apply {
            moveTo(cx, cy - r * 1.08f)
            lineTo(cx + r * 1.08f, cy)
            lineTo(cx, cy + r * 1.08f)
            lineTo(cx - r * 1.08f, cy)
            close()
        }
        drawPath(ring, color = OreoColors.Border, style = Stroke(width = 1.5f))

        val star = Path().apply {
            moveTo(cx, cy - r)
            quadraticTo(cx + r * 0.14f, cy - r * 0.14f, cx + r, cy)
            quadraticTo(cx + r * 0.14f, cy + r * 0.14f, cx, cy + r)
            quadraticTo(cx - r * 0.14f, cy + r * 0.14f, cx - r, cy)
            quadraticTo(cx - r * 0.14f, cy - r * 0.14f, cx, cy - r)
            close()
        }
        drawPath(star, color = OreoColors.OffWhite)

        val inner = Path().apply {
            val ir = r * 0.28f
            moveTo(cx, cy - ir)
            lineTo(cx + ir, cy)
            lineTo(cx, cy + ir)
            lineTo(cx - ir, cy)
            close()
        }
        drawPath(inner, color = OreoColors.InkBlack)
        drawCircle(color = OreoColors.Silver, radius = r * 0.08f, center = Offset(cx, cy))
    }
}

@Composable
fun ThinkingDots(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "dots")
    val a1 by transition.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "d1"
    )
    val a2 by transition.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650, delayMillis = 160), RepeatMode.Reverse),
        label = "d2"
    )
    val a3 by transition.animateFloat(
        initialValue = 0.25f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650, delayMillis = 320), RepeatMode.Reverse),
        label = "d3"
    )
    Row(
        modifier = modifier.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        listOf(a1, a2, a3).forEach { alpha ->
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(OreoColors.Silver.copy(alpha = alpha))
            )
        }
    }
}

private sealed class MdBlock {
    data class TextBlock(val text: String) : MdBlock()
    data class CodeBlock(val lang: String, val code: String) : MdBlock()
}

private fun splitMarkdownBlocks(raw: String): List<MdBlock> {
    val blocks = mutableListOf<MdBlock>()
    val regex = Regex("```([a-zA-Z0-9_+-]*)\\n([\\s\\S]*?)```")
    var lastIndex = 0
    for (match in regex.findAll(raw)) {
        if (match.range.first > lastIndex) {
            val before = raw.substring(lastIndex, match.range.first).trim()
            if (before.isNotEmpty()) blocks.add(MdBlock.TextBlock(before))
        }
        blocks.add(
            MdBlock.CodeBlock(
                lang = match.groupValues[1].trim(),
                code = match.groupValues[2].trimEnd()
            )
        )
        lastIndex = match.range.last + 1
    }
    if (lastIndex < raw.length) {
        val tail = raw.substring(lastIndex).trim()
        if (tail.isNotEmpty()) blocks.add(MdBlock.TextBlock(tail))
    }
    if (blocks.isEmpty() && raw.isNotBlank()) {
        blocks.add(MdBlock.TextBlock(raw))
    }
    return blocks
}

private fun formatInlineMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        var i = 0
        while (i < text.length) {
            when {
                text.startsWith("**", i) -> {
                    val end = text.indexOf("**", i + 2)
                    if (end != -1) {
                        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = OreoColors.OffWhite)) {
                            append(text.substring(i + 2, end))
                        }
                        i = end + 2
                    } else {
                        append(text[i])
                        i++
                    }
                }
                text[i] == '`' -> {
                    val end = text.indexOf('`', i + 1)
                    if (end != -1) {
                        withStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = OreoColors.Graphite,
                                color = OreoColors.OffWhite,
                                fontSize = 13.sp
                            )
                        ) {
                            append(" ${text.substring(i + 1, end)} ")
                        }
                        i = end + 1
                    } else {
                        append(text[i])
                        i++
                    }
                }
                else -> {
                    append(text[i])
                    i++
                }
            }
        }
    }
}

@Composable
fun NativeMarkdown(text: String, modifier: Modifier = Modifier) {
    val blocks = remember(text) { splitMarkdownBlocks(text) }
    val clipboard = LocalClipboardManager.current

    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            blocks.forEach { block ->
                when (block) {
                    is MdBlock.TextBlock -> {
                        Text(
                            text = formatInlineMarkdown(block.text),
                            color = OreoColors.OffWhite,
                            fontSize = 15.sp,
                            lineHeight = 22.sp
                        )
                    }
                    is MdBlock.CodeBlock -> {
                        var copied by remember(block.code) { mutableStateOf(false) }
                        Surface(
                            color = OreoColors.CodeBg,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, OreoColors.Border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(OreoColors.Charcoal)
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = block.lang.ifBlank { "code" }.uppercase(),
                                        color = OreoColors.Muted,
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                    Text(
                                        text = if (copied) "Copied" else "Copy",
                                        color = if (copied) OreoColors.StatusOk else OreoColors.Silver,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                clipboard.setText(AnnotatedString(block.code))
                                                copied = true
                                            }
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = block.code,
                                    color = OreoColors.Silver,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    modifier = Modifier
                                        .horizontalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CollapsibleThoughtCard(thought: String) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = OreoColors.Charcoal,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, OreoColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Thinking",
                    color = OreoColors.Muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = OreoColors.Muted,
                    modifier = Modifier.size(18.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Text(
                    text = thought,
                    color = OreoColors.Muted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
fun ForceUpdateScreen(
    updateInfo: UpdateInfo,
    onDownloadClick: () -> Unit
) {
    val lines = remember(updateInfo.releaseNotes) {
        updateInfo.releaseNotes
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OreoColors.InkBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            GemLogoCanvas(size = 56.dp, animate = true)
            Text(
                text = "Update Available",
                color = OreoColors.OffWhite,
                fontSize = 26.sp,
                fontWeight = FontWeight.SemiBold
            )
            Surface(
                color = OreoColors.Graphite,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, OreoColors.Border)
            ) {
                Text(
                    text = "v${updateInfo.currentVersion}  →  v${updateInfo.latestVersion}",
                    color = OreoColors.Silver,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            Text(
                text = "A newer release of OreoGem is required to keep your chat experience up to date.",
                color = OreoColors.Muted,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            Surface(
                color = OreoColors.Charcoal,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, OreoColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "What's new",
                        color = OreoColors.OffWhite,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    HorizontalDivider(color = OreoColors.Border)
                    lines.forEach { line ->
                        Text(
                            text = line,
                            color = OreoColors.Silver,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        }

        Button(
            onClick = onDownloadClick,
            colors = ButtonDefaults.buttonColors(
                containerColor = OreoColors.OffWhite,
                contentColor = OreoColors.InkBlack
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(
                text = "Download Update (v${updateInfo.latestVersion})",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionSettingsSheet(
    config: SessionConfig,
    status: SessionStatus?,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveAndConnect: (String, String) -> Unit,
    onClearCookies: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var psid by remember(config.psid) { mutableStateOf(config.psid) }
    var psidts by remember(config.psidts) { mutableStateOf(config.psidts) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = OreoColors.Silver,
        unfocusedBorderColor = OreoColors.Border,
        focusedTextColor = OreoColors.OffWhite,
        unfocusedTextColor = OreoColors.OffWhite,
        cursorColor = OreoColors.OffWhite,
        focusedContainerColor = OreoColors.InkBlack,
        unfocusedContainerColor = OreoColors.InkBlack
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OreoColors.Charcoal,
        contentColor = OreoColors.OffWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Direct Gemini Session",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = OreoColors.OffWhite
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = OreoColors.Muted)
                }
            }

            Text(
                text = "Connects straight from your Oreo phone to gemini.google.com — no Render server, no API key, no WebView. Works in Guest Mode immediately, or paste cookies below for your full account.",
                fontSize = 13.sp,
                color = OreoColors.Muted,
                lineHeight = 18.sp
            )

            if (status != null) {
                val dotColor = when {
                    status.connected && !status.isGuest -> OreoColors.StatusOk
                    status.connected -> OreoColors.StatusWarn
                    else -> OreoColors.StatusErr
                }
                Surface(
                    color = OreoColors.InkBlack,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, OreoColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = status.message,
                            color = OreoColors.Silver,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            OutlinedTextField(
                value = psid,
                onValueChange = { psid = it },
                label = { Text("__Secure-1PSID (Optional for Guest Mode)", color = OreoColors.Muted) },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = psidts,
                onValueChange = { psidts = it },
                label = { Text("__Secure-1PSIDTS (Optional)", color = OreoColors.Muted) },
                singleLine = true,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onSaveAndConnect(psid, psidts) },
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = OreoColors.OffWhite,
                    contentColor = OreoColors.InkBlack
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        color = OreoColors.InkBlack,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Text(
                        text = if (psid.isBlank()) "Connect in Guest Mode" else "Save Cookies & Connect",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            if (config.hasCookies) {
                OutlinedButton(
                    onClick = {
                        psid = ""
                        psidts = ""
                        onClearCookies()
                    },
                    enabled = !isBusy,
                    border = BorderStroke(1.dp, OreoColors.Border),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = OreoColors.Silver),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Text("Switch to Guest Mode")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelPickerSheet(
    models: List<GeminiDirectClient.ModelOption>,
    selectedModelId: String,
    isGuest: Boolean,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = OreoColors.Charcoal,
        contentColor = OreoColors.OffWhite
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Select Gemini Model",
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                color = OreoColors.OffWhite
            )
            if (isGuest) {
                Text(
                    text = "Guest Mode uses Gemini Auto. Add cookies in Settings to switch between Flash & Pro.",
                    fontSize = 12.sp,
                    color = OreoColors.Muted,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            models.forEach { model ->
                val isSelected = model.id == selectedModelId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) OreoColors.Graphite else OreoColors.InkBlack)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) OreoColors.Silver else OreoColors.Border,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { onSelect(model.id) }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = model.label,
                        color = OreoColors.OffWhite,
                        fontSize = 14.sp
                    )
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = OreoColors.OffWhite,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
