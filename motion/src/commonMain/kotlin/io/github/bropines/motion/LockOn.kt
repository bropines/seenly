package io.github.bropines.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.min

/**
 * Corner brackets that lock on to [target], a rectangle in this composable's
 * pixels, the way a camera marks a code it found: they snap in from wide with
 * a ping when a target appears, glide after it while it moves (a new
 * rectangle every frame or every tenth of a second both work), and fade once
 * [target] is null again. Fill the area the rectangle is measured in.
 */
@Composable
public fun LockOnBrackets(
    target: Rect?,
    color: Color,
    modifier: Modifier = Modifier,
    stroke: Dp = 3.dp,
    /** How the brackets close in on a new target; a theme's fast spatial spring follows Material motion. */
    snap: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow),
    /** How they follow a moving target; a theme's default spatial spring. */
    glide: FiniteAnimationSpec<Rect> = spring(stiffness = Spring.StiffnessMediumLow),
    /** A light tick of the haptics as the brackets lock on. */
    haptic: Boolean = true,
) {
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val rect = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    val alpha = remember { Animatable(0f) }
    val grow = remember { Animatable(1f) }
    val ping = remember { Animatable(1f) }
    var locked by remember { mutableStateOf(false) }
    LaunchedEffect(target) {
        if (target == null) {
            if (locked) {
                locked = false
                scope.launch { alpha.animateTo(0f, tween(220)) }
            }
            return@LaunchedEffect
        }
        if (!locked) {
            locked = true
            rect.snapTo(target)
            if (haptic) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
            scope.launch { grow.snapTo(1.8f); grow.animateTo(1f, snap) }
            scope.launch { ping.snapTo(0f); ping.animateTo(1f, tween(800, easing = FastOutSlowInEasing)) }
            scope.launch { alpha.animateTo(1f, tween(120)) }
        } else {
            scope.launch { rect.animateTo(target, glide) }
        }
    }
    Canvas(modifier) {
        val a = alpha.value
        if (a <= 0.01f) return@Canvas
        val r = rect.value
        val s = grow.value
        val left = r.center.x - r.width * s / 2
        val right = r.center.x + r.width * s / 2
        val top = r.center.y - r.height * s / 2
        val bottom = r.center.y + r.height * s / 2
        val arm = min(right - left, bottom - top) * 0.25f
        val width = stroke.toPx()
        val c = color.copy(alpha = color.alpha * a)
        fun corner(x: Float, y: Float, dx: Float, dy: Float) {
            drawLine(c, Offset(x, y), Offset(x + dx * arm, y), width, cap = StrokeCap.Round)
            drawLine(c, Offset(x, y), Offset(x, y + dy * arm), width, cap = StrokeCap.Round)
        }
        corner(left, top, 1f, 1f)
        corner(right, top, -1f, 1f)
        corner(left, bottom, 1f, -1f)
        corner(right, bottom, -1f, -1f)
        // The ping: a rounded outline that swells out of the brackets and fades, over a brief glow.
        val p = ping.value
        if (p < 1f) {
            val spread = 1f + 0.5f * p
            val half = Size(r.width * spread / 2, r.height * spread / 2)
            drawRoundRect(
                color.copy(alpha = color.alpha * a * 0.9f * (1f - p)),
                topLeft = Offset(r.center.x - half.width, r.center.y - half.height),
                size = Size(half.width * 2, half.height * 2),
                cornerRadius = CornerRadius(arm * 0.6f),
                style = Stroke(width * 1.2f * (1f - p) + 0.5f),
            )
            drawRoundRect(
                color.copy(alpha = color.alpha * a * 0.3f * (1f - p) * (1f - p)),
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                cornerRadius = CornerRadius(arm * 0.4f),
            )
        }
    }
}
