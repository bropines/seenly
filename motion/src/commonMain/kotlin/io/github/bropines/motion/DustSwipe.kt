package io.github.bropines.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** How far the card is pulled, as [DustSwipeToDelete]'s background sees it. */
@Immutable
public class SwipeProgress(
    /** From 0 at rest to 1 where letting go deletes; more past it. */
    public val pulled: Float,
    /** Past the point where letting go deletes. */
    public val armed: Boolean,
    /** From 0 to 1 while the card blows away as dust. */
    public val crumbled: Float,
)

/**
 * A row that is deleted by pulling it to the left. Let go past [threshold] of
 * its width and the whole row, what the pull uncovered too, crumbles into
 * dust that blows off to the left, its right end first; let go short of that and it springs back. The haptics tick as the
 * pull crosses the threshold either way. [onDelete] comes once the dust has
 * gone: remove the row then.
 *
 * [background] is what the pull uncovers (a bin on red, say); it is drawn only
 * while the card is off its place, and crumbles with it.
 */
@Composable
public fun DustSwipeToDelete(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    threshold: Float = 0.35f,
    grain: Dp = 5.dp,
    durationMillis: Int = 900,
    /** How a card let go short of [threshold] goes back; a theme's default spatial spring follows Material motion. */
    springBack: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
    background: @Composable BoxScope.(SwipeProgress) -> Unit = {},
    content: @Composable () -> Unit,
) {
    val offset = remember { Animatable(0f) }
    val dissolve = remember { Animatable(0f) }
    var width by remember { mutableIntStateOf(0) }
    var dust by remember { mutableStateOf<Dust?>(null) }
    var armed by remember { mutableStateOf(false) }
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val cell = with(LocalDensity.current) { grain.toPx() }
    val reach = with(LocalDensity.current) { 140.dp.toPx() }
    Box(
        modifier
            .onSizeChanged { width = it.width }
            // The whole row, what the pull uncovered included, is what turns to dust.
            .drawWithContent {
                val crumbling = dust
                if (crumbling == null) {
                    // Recorded every frame, so the dust starts from exactly what was on screen.
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                } else {
                    drawDust(crumbling, dissolve.value)
                }
            }
            .pointerInput(threshold) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dust != null) return@detectHorizontalDragGestures
                        if (width > 0 && -offset.value > width * threshold) {
                            scope.launch {
                                dust = Dust(layer.toImageBitmap(), cell, reach)
                                dissolve.animateTo(1f, tween(durationMillis, easing = LinearEasing))
                                onDelete()
                            }
                        } else {
                            armed = false
                            scope.launch { offset.animateTo(0f, springBack) }
                        }
                    },
                    onDragCancel = {
                        if (dust == null) {
                            armed = false
                            scope.launch { offset.animateTo(0f, springBack) }
                        }
                    },
                ) { change, by ->
                    if (dust != null) return@detectHorizontalDragGestures
                    change.consume()
                    val next = (offset.value + by).coerceIn(-width.toFloat(), 0f)
                    scope.launch { offset.snapTo(next) }
                    val past = width > 0 && -next > width * threshold
                    if (past != armed) {
                        armed = past
                        haptics.performHapticFeedback(
                            if (past) HapticFeedbackType.GestureThresholdActivate else HapticFeedbackType.SegmentFrequentTick,
                        )
                    }
                }
            },
    ) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = if (offset.value < -0.5f) 1f else 0f }) {
            val pulled = if (width > 0) -offset.value / (width * threshold) else 0f
            background(SwipeProgress(pulled, armed, dissolve.value))
        }
        Box(Modifier.offset { IntOffset(offset.value.roundToInt(), 0) }) { content() }
    }
}

/** A picture cut into square grains of [cell] pixels, each with its own way of blowing off. */
internal class Dust(val picture: ImageBitmap, cell: Float, reach: Float) {
    val grains: List<Grain> = buildList {
        val step = cell.roundToInt().coerceAtLeast(2)
        val random = Random(picture.width * 31 + picture.height)
        for (y in 0 until picture.height step step) {
            for (x in 0 until picture.width step step) {
                val across = x.toFloat() / picture.width
                add(
                    Grain(
                        x = x,
                        y = y,
                        size = IntSize(minOf(step, picture.width - x), minOf(step, picture.height - y)),
                        // The right end (what the pull uncovered) goes first and the dust blows left; with some scatter.
                        start = (1f - across) * 0.5f + random.nextFloat() * 0.15f,
                        driftX = -(0.35f + random.nextFloat() * 0.65f) * reach,
                        driftY = -(random.nextFloat() * 0.45f + 0.05f) * reach * 0.5f,
                        wobble = random.nextFloat() * 6.28f,
                    ),
                )
            }
        }
    }
}

internal class Grain(
    val x: Int,
    val y: Int,
    val size: IntSize,
    /** When, in the dissolve's 0..1, this grain sets off; it takes [GRAIN_LIFE] of it to go. */
    val start: Float,
    val driftX: Float,
    val driftY: Float,
    val wobble: Float,
)

/** The share of the whole dissolve a single grain takes to blow away. */
internal const val GRAIN_LIFE = 0.35f

/** The grains [progress] of the way through blowing off. */
private fun DrawScope.drawDust(dust: Dust, progress: Float) {
    for (g in dust.grains) {
        val t = ((progress - g.start) / GRAIN_LIFE).coerceIn(0f, 1f)
        if (t >= 1f) continue
        val dx = g.driftX * t * t
        val dy = g.driftY * t + sin(g.wobble + t * 6f) * 3f * t
        drawImage(
            dust.picture,
            srcOffset = IntOffset(g.x, g.y),
            srcSize = g.size,
            dstOffset = IntOffset((g.x + dx).roundToInt(), (g.y + dy).roundToInt()),
            dstSize = g.size,
            alpha = 1f - t,
        )
    }
}
