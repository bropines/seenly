package io.github.bropines.motion

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas

/**
 * A band of light running down [area] (in this composable's pixels) over and
 * over: something in it is being read or worked on. Pairs with [drawWashIn]
 * for the result coming in. Fill the area [area] is measured in.
 */
@Composable
public fun ScanSweep(area: Rect, tint: Color, modifier: Modifier = Modifier, periodMillis: Int = 1500) {
    val phase by rememberInfiniteTransition(label = "scan").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(periodMillis, easing = LinearEasing), RepeatMode.Restart),
        label = "scan",
    )
    Box(
        modifier.drawBehind {
            if (area.isEmpty) return@drawBehind
            val band = area.height * 0.22f
            val top = area.top - band + (area.height + band) * phase
            val from = top.coerceAtLeast(area.top)
            val until = (top + band).coerceAtMost(area.bottom)
            if (until <= from) return@drawBehind
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.85f to tint.copy(alpha = 0.28f),
                    1f to Color.White.copy(alpha = 0.5f),
                    startY = top,
                    endY = top + band,
                ),
                topLeft = Offset(area.left, from),
                size = Size(area.width, until - from),
            )
        },
    )
}

/**
 * [content] washing in over [bounds] from the top: shown down to [progress]
 * (0 to 1) of the way, with a soft edge and a faint [glint] riding it, and
 * [behind] (what it replaces, if anything) still showing below the edge.
 * Animate [progress] with an `Animatable` and call this from a draw phase;
 * at 1 just draw [content] instead.
 */
public fun DrawScope.drawWashIn(
    progress: Float,
    bounds: Rect,
    glint: Color = Color.White.copy(alpha = 0.22f),
    behind: (DrawScope.() -> Unit)? = null,
    content: DrawScope.() -> Unit,
) {
    val soft = bounds.height * 0.14f
    val front = -soft + (bounds.height + soft) * progress
    if (behind != null) clipRect(bounds.left, bounds.top + front + soft / 2, bounds.right, bounds.bottom) { behind() }
    drawIntoCanvas { canvas ->
        canvas.saveLayer(bounds, Paint())
        content()
        // Keeps what is above the edge, fades it out across the edge, drops what is below.
        drawRect(
            Brush.verticalGradient(
                0f to Color.Black,
                1f to Color.Transparent,
                startY = bounds.top + front,
                endY = bounds.top + front + soft,
            ),
            topLeft = bounds.topLeft,
            size = bounds.size,
            blendMode = BlendMode.DstIn,
        )
        canvas.restore()
    }
    if (glint.alpha > 0f) {
        val half = soft * 0.5f
        val middle = bounds.top + front + soft / 2
        clipRect(bounds.left, bounds.top, bounds.right, bounds.bottom) {
            drawRect(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.5f to glint.copy(alpha = glint.alpha * (1f - progress)),
                    1f to Color.Transparent,
                    startY = middle - half,
                    endY = middle + half,
                ),
                topLeft = Offset(bounds.left, middle - half),
                size = Size(bounds.width, half * 2),
            )
        }
    }
}
