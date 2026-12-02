package io.github.bropines.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * How far a loupe is shown, 0 to 1: it springs in, with a little overshoot,
 * while [shown] and shrinks away quickly once not. Read the value in a draw
 * phase and hand it to [drawLoupe].
 */
@Composable
public fun rememberLoupeAppearance(
    shown: Boolean,
    /** A theme's fast spatial spring follows Material motion. */
    enter: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
    exit: FiniteAnimationSpec<Float> = tween(140),
): State<Float> {
    val appearance = remember { Animatable(0f) }
    LaunchedEffect(shown) { appearance.animateTo(if (shown) 1f else 0f, if (shown) enter else exit) }
    return appearance.asState()
}

/**
 * Where a loupe of [radius] goes for a finger at [touch] in a space of [size]:
 * [gap] above the finger, so the finger does not hide it, or below it when
 * there is no room above; kept inside sideways.
 */
public fun loupeCenter(touch: Offset, size: Size, radius: Float, gap: Float): Offset {
    val x = touch.x.coerceIn(radius, maxOf(radius, size.width - radius))
    val above = touch.y - gap - radius
    return Offset(x, if (above < radius) touch.y + gap + radius else above)
}

/** What a loupe looks like. */
public class LoupeStyle(
    public val radius: Dp = 56.dp,
    public val zoom: Float = 2.6f,
    public val ring: Color = Color.White,
    public val accent: Color? = null,
    public val crosshair: Color? = Color.White,
    public val backdrop: Color = Color.Black,
)

/**
 * A round magnifier at [center], showing what [content] draws around [focus]
 * [LoupeStyle.zoom] times larger, with cross hairs on [focus]. [content]
 * draws in the same coordinates as the rest of the scope; anything it draws
 * is magnified, so give lines a stroke divided by the zoom to keep them thin.
 * [appearance] (see [rememberLoupeAppearance]) grows and fades it.
 */
public fun DrawScope.drawLoupe(
    center: Offset,
    focus: Offset,
    appearance: Float,
    style: LoupeStyle = LoupeStyle(),
    content: DrawScope.() -> Unit,
) {
    if (appearance <= 0.01f) return
    val radius = style.radius.toPx() * (0.55f + 0.45f * appearance)
    val lens = Path().apply { addOval(Rect(center, radius)) }
    drawCircle(Color.Black.copy(alpha = 0.35f * appearance), radius + 6.dp.toPx(), center)
    clipPath(lens) {
        drawRect(style.backdrop.copy(alpha = appearance), center - Offset(radius, radius), Size(radius * 2, radius * 2))
        withTransform({
            translate(center.x, center.y)
            scale(style.zoom, style.zoom, Offset.Zero)
            translate(-focus.x, -focus.y)
        }) { content() }
        style.crosshair?.let { hair ->
            val arm = 7.dp.toPx()
            val c = hair.copy(alpha = hair.alpha * 0.9f * appearance)
            drawLine(c, center - Offset(arm, 0f), center + Offset(arm, 0f), 1.dp.toPx())
            drawLine(c, center - Offset(0f, arm), center + Offset(0f, arm), 1.dp.toPx())
        }
    }
    drawCircle(style.ring.copy(alpha = style.ring.alpha * appearance), radius, center, style = Stroke(3.dp.toPx()))
    style.accent?.let { drawCircle(it.copy(alpha = it.alpha * appearance), radius - 2.5.dp.toPx(), center, style = Stroke(1.5.dp.toPx())) }
}
