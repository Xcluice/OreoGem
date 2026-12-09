package com.xcluice.oreogem.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

sealed interface Blk
data class PBlk(val t: String) : Blk
data class HBlk(val lvl: Int, val t: String) : Blk
data class CBlk(val lang: String, val code: String) : Blk
data class LBlk(val marker: String, val t: String, val indent: Int) : Blk

private val bulletRe = Regex("^[-*•]\\s+.*")
private val numberRe = Regex("^\\d+[.)]\\s+.*")
private val inlineRe = Regex("\\*\\*(.+?)\\*\\*|`([^`]+)`|\\*(?!\\s)(.+?)(?<!\\s)\\*|\\[([^\\]]+)\\]\\(([^)]+)\\)")

fun parseBlocks(src: String): List<Blk> {
    val out = mutableListOf<Blk>()
    val lines = src.split("\n")
    val para = StringBuilder()
    fun flush() {
        if (para.isNotBlank()) out.add(PBlk(para.toString().trim()))
        para.clear()
    }
    var i = 0
    while (i < lines.size) {
        val ln = lines[i]
        val tr = ln.trimStart()
        if (tr.startsWith("```")) {
            flush()
            val lang = tr.removePrefix("```").trim()
            val sb = StringBuilder()
            i++
            while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                sb.append(lines[i]).append('\n')
                i++
            }
            out.add(CBlk(lang, sb.toString().trimEnd('\n')))
            i++
            continue
        }
        if (tr.startsWith("|")) {
            flush()
            val sb = StringBuilder()
            while (i < lines.size && lines[i].trimStart().startsWith("|")) {
                sb.append(lines[i].trim()).append('\n')
                i++
            }
            out.add(CBlk("table", sb.toString().trimEnd('\n')))
            continue
        }
        when {
            tr.isBlank() -> flush()
            tr.startsWith("#") -> {
                flush()
                val n = tr.takeWhile { it == '#' }.length
                if (n in 1..6 && tr.getOrNull(n) == ' ') {
                    out.add(HBlk(n, tr.drop(n + 1).trim()))
                } else {
                    para.append(ln).append(' ')
                }
            }
            bulletRe.matches(tr) -> {
                flush()
                out.add(LBlk("•", tr.drop(1).trim(), (ln.length - tr.length) / 2))
            }
            numberRe.matches(tr) -> {
                flush()
                out.add(LBlk(tr.substringBefore(' '), tr.substringAfter(' ').trim(), (ln.length - tr.length) / 2))
            }
            else -> para.append(ln).append(' ')
        }
        i++
    }
    flush()
    return out
}

fun inlineText(text: String, codeBg: Color, linkColor: Color): AnnotatedString = buildAnnotatedString {
    var last = 0
    for (m in inlineRe.findAll(text)) {
        append(text.substring(last, m.range.first))
        when {
            m.groups[1] != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(m.groupValues[1]) }
            m.groups[2] != null -> withStyle(
                SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg, fontSize = 0.92.em)
            ) { append(m.groupValues[2]) }
            m.groups[3] != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(m.groupValues[3]) }
            else -> withStyle(
                SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
            ) { append(m.groupValues[4]) }
        }
        last = m.range.last + 1
    }
    append(text.substring(last))
}

@Composable
fun Markdown(text: String, modifier: Modifier = Modifier) {
    val p = LocalP.current
    val blocks = remember(text) { parseBlocks(text) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { b ->
            when (b) {
                is PBlk -> Text(
                    inlineText(b.t, p.high, p.accent),
                    color = p.text, fontSize = 16.sp, lineHeight = 25.sp
                )
                is HBlk -> Text(
                    inlineText(b.t, p.high, p.accent),
                    color = p.text,
                    fontSize = when (b.lvl) { 1 -> 24.sp; 2 -> 21.sp; else -> 18.sp },
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp)
                )
                is LBlk -> Row(Modifier.padding(start = (b.indent * 16).dp)) {
                    Text(
                        b.marker, color = p.dim, fontSize = 16.sp, lineHeight = 25.sp,
                        modifier = Modifier.width(24.dp)
                    )
                    Text(
                        inlineText(b.t, p.high, p.accent),
                        color = p.text, fontSize = 16.sp, lineHeight = 25.sp
                    )
                }
                is CBlk -> CodeBox(b.lang, b.code)
            }
        }
    }
}

@Composable
fun CodeBox(lang: String, code: String) {
    val p = LocalP.current
    val clip = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(p.surface)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(p.high)
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                lang.ifBlank { "code" }, color = p.dim, fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Row(
                Modifier
                    .pressable {
                        clip.setText(AnnotatedString(code))
                        copied = true
                    }
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CopyIcon(p.dim, 16.dp)
                Spacer(Modifier.width(6.dp))
                Text(if (copied) "Copied" else "Copy", color = p.dim, fontSize = 12.sp)
            }
        }
        Box(Modifier.horizontalScroll(rememberScrollState()).padding(14.dp)) {
            Text(
                code, color = p.text, fontSize = 13.sp, lineHeight = 20.sp,
                fontFamily = FontFamily.Monospace, softWrap = false
            )
        }
    }
}
