@file:OptIn(ExperimentalFoundationApi::class)

package com.xcluice.oreogem.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Immutable
class GPalette(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val high: Color,
    val text: Color,
    val dim: Color,
    val line: Color,
    val accent: Color
)

val DarkP = GPalette(
    dark = true,
    bg = Color(0xFF131314),
    surface = Color(0xFF1E1F20),
    high = Color(0xFF2A2B2D),
    text = Color(0xFFE6E6E6),
    dim = Color(0xFF9A9A9E),
    line = Color(0xFF38393B),
    accent = Color(0xFFB8C4D6)
)

val LightP = GPalette(
    dark = false,
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFF1F2F4),
    high = Color(0xFFE4E5E8),
    text = Color(0xFF1B1B1D),
    dim = Color(0xFF6B6C70),
    line = Color(0xFFD8D9DC),
    accent = Color(0xFF5C6B82)
)

val LocalP = staticCompositionLocalOf { DarkP }

/** Press feedback without any tap highlight / ripple: a springy scale-down. */
fun Modifier.pressable(
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 700f),
        label = "press"
    )
    this
        .graphicsLayer {
            scaleX = s
            scaleY = s
        }
        .combinedClickable(
            interactionSource = src,
            indication = null,
            enabled = enabled,
            onLongClick = onLongClick,
            onClick = onClick
        )
}

/** Fade + rise entrance, staggered by [index]. */
@Composable
fun Stagger(index: Int, content: @Composable () -> Unit) {
    val a = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 80L)
        a.animateTo(1f, tween(560, easing = FastOutSlowInEasing))
    }
    Box(
        Modifier.graphicsLayer {
            alpha = a.value
            translationY = (1f - a.value) * 42f
        }
    ) { content() }
}

/** OreoGem's own faceted gem mark. Spins while [spinning], otherwise floats gently. */
@Composable
fun Gem(box: Dp, modifier: Modifier = Modifier, spinning: Boolean = false) {
    val p = LocalP.current
    val t = rememberInfiniteTransition(label = "gem")
    val ph by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (spinning) 1500 else 4600, easing = LinearEasing)
        ),
        label = "gemPhase"
    )
    val sx = if (spinning) 0.5f + 0.5f * abs(cos(ph * 3.1415927f)) else 1f
    val bob = if (spinning) 0f else sin(ph * 6.2831855f)
    val k = if (p.dark) 1f else 0.42f
    fun g(v: Int): Color {
        val f = v / 255f * k
        return Color(f, f, f, 1f)
    }
    Canvas(
        modifier
            .size(box)
            .graphicsLayer {
                scaleX = sx
                translationY = bob * size.height * 0.05f
            }
    ) {
        val w = size.width
        val u = w / 52f
        val off = (size.height - 40f * u) / 2f
        fun pt(x: Float, y: Float) = Offset((x - 28f) * u, off + (y - 40f) * u)
        fun tri(a: Offset, b: Offset, c: Offset): Path = Path().apply {
            moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); close()
        }
        val facets = listOf(
            tri(pt(38f, 40f), pt(47f, 52f), pt(28f, 52f)) to g(214),
            tri(pt(38f, 40f), pt(54f, 40f), pt(47f, 52f)) to g(245),
            tri(pt(54f, 40f), pt(61f, 52f), pt(47f, 52f)) to g(255),
            tri(pt(54f, 40f), pt(70f, 40f), pt(61f, 52f)) to g(224),
            tri(pt(70f, 40f), pt(80f, 52f), pt(61f, 52f)) to g(196),
            tri(pt(28f, 52f), pt(47f, 52f), pt(54f, 80f)) to g(158),
            tri(pt(47f, 52f), pt(61f, 52f), pt(54f, 80f)) to g(207),
            tri(pt(61f, 52f), pt(80f, 52f), pt(54f, 80f)) to g(138)
        )
        facets.forEach { (path, c) -> drawPath(path, c) }

        val outline = Path().apply {
            moveTo(pt(38f, 40f).x, pt(38f, 40f).y)
            lineTo(pt(70f, 40f).x, pt(70f, 40f).y)
            lineTo(pt(80f, 52f).x, pt(80f, 52f).y)
            lineTo(pt(54f, 80f).x, pt(54f, 80f).y)
            lineTo(pt(28f, 52f).x, pt(28f, 52f).y)
            close()
        }
        clipPath(outline) {
            val x0 = (-16f + ph * 84f) * u
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = if (p.dark) 0.55f else 0.35f),
                        Color.Transparent
                    ),
                    start = Offset(x0, off),
                    end = Offset(x0 + 14f * u, off + 40f * u)
                )
            )
        }
    }
}

@Composable
fun MicIcon(tint: Color, box: Dp = 22.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val sw = w * 0.09f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.36f, w * 0.08f),
            size = Size(w * 0.28f, w * 0.5f),
            cornerRadius = CornerRadius(w * 0.14f)
        )
        drawArc(
            color = tint,
            startAngle = 0f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.24f, w * 0.28f),
            size = Size(w * 0.52f, w * 0.44f),
            style = Stroke(sw, cap = StrokeCap.Round)
        )
        drawLine(tint, Offset(w * 0.5f, w * 0.72f), Offset(w * 0.5f, w * 0.88f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.36f, w * 0.9f), Offset(w * 0.64f, w * 0.9f), sw, StrokeCap.Round)
    }
}

@Composable
fun CopyIcon(tint: Color, box: Dp = 20.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        val sw = w * 0.09f
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.32f, w * 0.32f),
            size = Size(w * 0.52f, w * 0.52f),
            cornerRadius = CornerRadius(w * 0.1f),
            style = Stroke(sw)
        )
        val back = Path().apply {
            moveTo(w * 0.22f, w * 0.62f)
            lineTo(w * 0.22f, w * 0.2f)
            quadraticBezierTo(w * 0.22f, w * 0.16f, w * 0.26f, w * 0.16f)
            lineTo(w * 0.62f, w * 0.16f)
        }
        drawPath(back, tint, style = Stroke(sw, cap = StrokeCap.Round))
    }
}

@Composable
fun StopIcon(tint: Color, box: Dp = 18.dp) {
    Canvas(Modifier.size(box)) {
        val w = this.size.width
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.22f, w * 0.22f),
            size = Size(w * 0.56f, w * 0.56f),
            cornerRadius = CornerRadius(w * 0.12f)
        )
    }
}
