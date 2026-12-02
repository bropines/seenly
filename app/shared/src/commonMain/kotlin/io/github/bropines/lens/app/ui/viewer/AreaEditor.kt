package io.github.bropines.lens.app.ui.viewer

import androidx.compose.foundation.Canvas
import io.github.bropines.motion.LoupeStyle
import io.github.bropines.motion.drawLoupe
import io.github.bropines.motion.loupeCenter
import io.github.bropines.motion.rememberLoupeAppearance
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.bropines.lens.app.resources.Res
import io.github.bropines.lens.app.resources.cancel
import io.github.bropines.lens.app.resources.viewer_area
import io.github.bropines.lens.app.resources.viewer_area_auto
import io.github.bropines.lens.app.resources.viewer_area_hint
import io.github.bropines.lens.app.resources.viewer_area_read
import io.github.bropines.lens.app.resources.viewer_whole_image
import io.github.bropines.lens.protocol.Region
import org.jetbrains.compose.resources.stringResource

/** The least of the picture that can be chosen, along each side. */
private const val MIN_PART = 0.1f

/** What a finger put down on the frame holds: any of its sides, or all of it. */
internal data class Grip(val left: Boolean, val top: Boolean, val right: Boolean, val bottom: Boolean)

/** What [at] takes hold of on [frame], within [reach] of its sides; null when that is nothing. */
internal fun gripAt(frame: Rect, at: Offset, reach: Float): Grip? {
    if (!frame.inflate(reach).contains(at)) return null
    fun near(a: Float, b: Float) = kotlin.math.abs(a - b) <= reach
    // Of two sides in reach (a small frame), the nearer one.
    val left = near(at.x, frame.left) && at.x <= frame.center.x
    val top = near(at.y, frame.top) && at.y <= frame.center.y
    val right = near(at.x, frame.right) && !left
    val bottom = near(at.y, frame.bottom) && !top
    return if (left || top || right || bottom) Grip(left, top, right, bottom) else Grip(true, true, true, true)
}

/** [this] with what [grip] holds moved by [by], both in shares of the picture; it stays inside the picture. */
internal fun Region.dragged(grip: Grip, by: Offset): Region {
    if (grip.left && grip.right) {
        return copy(left = (left + by.x).coerceIn(0f, 1f - width), top = (top + by.y).coerceIn(0f, 1f - height))
    }
    val l = if (grip.left) (left + by.x).coerceIn(0f, maxOf(0f, right - MIN_PART)) else left
    val t = if (grip.top) (top + by.y).coerceIn(0f, maxOf(0f, bottom - MIN_PART)) else top
    val r = if (grip.right) (right + by.x).coerceIn(minOf(1f, left + MIN_PART), 1f) else right
    val b = if (grip.bottom) (bottom + by.y).coerceIn(minOf(1f, top + MIN_PART), 1f) else bottom
    return Region(l, t, r - l, b - t)
}

/** Where [area] of the picture is, with the picture at [picture]. */
private fun Region.on(picture: Rect) = Rect(
    picture.left + left * picture.width,
    picture.top + top * picture.height,
    picture.left + right * picture.width,
    picture.top + bottom * picture.height,
)

/** [picture] darkened outside [frame], and a line around it. */
private fun DrawScope.drawArea(picture: Rect, frame: Rect, dim: Float, line: Color) {
    val shade = Color.Black.copy(alpha = dim)
    drawRect(shade, picture.topLeft, Size(picture.width, frame.top - picture.top))
    drawRect(shade, Offset(picture.left, frame.bottom), Size(picture.width, picture.bottom - frame.bottom))
    drawRect(shade, Offset(picture.left, frame.top), Size(frame.left - picture.left, frame.height))
    drawRect(shade, Offset(frame.right, frame.top), Size(picture.right - frame.right, frame.height))
    drawRect(Color.Black.copy(alpha = 0.4f), frame.topLeft, frame.size, style = Stroke(4.dp.toPx()))
    drawRect(line, frame.topLeft, frame.size, style = Stroke(2.dp.toPx()))
}

/** How much the loupe magnifies. */
private const val LOUPE_ZOOM = 2.6f

/**
 * The loupe over the editor, magnifying the point of [frame] that [grip]
 * moves: a corner, or where the finger is along a side.
 */
private fun DrawScope.drawAreaLoupe(
    image: ImageBitmap,
    picture: Rect,
    frame: Rect,
    grip: Grip,
    touch: Offset,
    shown: Float,
    accent: Color,
) {
    val focus = Offset(
        when {
            grip.left && !grip.right -> frame.left
            grip.right && !grip.left -> frame.right
            else -> touch.x.coerceIn(frame.left, frame.right)
        },
        when {
            grip.top && !grip.bottom -> frame.top
            grip.bottom && !grip.top -> frame.bottom
            else -> touch.y.coerceIn(frame.top, frame.bottom)
        },
    )
    val style = LoupeStyle(zoom = LOUPE_ZOOM, accent = accent)
    val center = loupeCenter(touch, size, style.radius.toPx(), gap = 64.dp.toPx())
    drawLoupe(center, focus, shown, style) {
        drawImage(
            image,
            dstOffset = IntOffset(picture.left.toInt(), picture.top.toInt()),
            dstSize = IntSize(picture.width.toInt(), picture.height.toInt()),
        )
        // The same dimming and edge as outside, thin at this zoom.
        val shade = Color.Black.copy(alpha = 0.6f)
        drawRect(shade, picture.topLeft, Size(picture.width, frame.top - picture.top))
        drawRect(shade, Offset(picture.left, frame.bottom), Size(picture.width, picture.bottom - frame.bottom))
        drawRect(shade, Offset(picture.left, frame.top), Size(frame.left - picture.left, frame.height))
        drawRect(shade, Offset(frame.right, frame.top), Size(picture.right - frame.right, frame.height))
        drawRect(accent, frame.topLeft, frame.size, style = Stroke(1.5.dp.toPx() / LOUPE_ZOOM))
    }
}

/** Over a page of which only [area] was read: what was left out is darkened. */
@Composable
internal fun AreaFrame(area: Region, picture: Rect) {
    val accent = MaterialTheme.colorScheme.primary
    Canvas(Modifier.fillMaxSize()) { drawArea(picture, area.on(picture), dim = 0.45f, line = accent) }
}

/**
 * Chooses the part of [image] to send: pull the frame's sides and corners, or
 * move it whole. [onChoose] gets the part, [Region.Whole] for everything, or
 * null for the page to be looked for, which is offered when [byHand] says the
 * part now sent was chosen rather than found.
 */
@Composable
internal fun AreaEditor(
    image: ImageBitmap,
    initial: Region,
    byHand: Boolean,
    onDismiss: () -> Unit,
    onChoose: (Region?) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AreaEditorContent(image, initial, byHand, onDismiss, onChoose)
    }
}

/** What [AreaEditor] shows in its window. */
@Composable
internal fun AreaEditorContent(
    image: ImageBitmap,
    initial: Region,
    byHand: Boolean,
    onDismiss: () -> Unit,
    onChoose: (Region?) -> Unit,
) {
    var area by remember { mutableStateOf(initial) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    // While a side or corner is pulled: the finger, what it holds, and the loupe showing what lies under it.
    var touch by remember { mutableStateOf(Offset.Zero) }
    var pulling by remember { mutableStateOf<Grip?>(null) }
    // The last edge pulled, for the loupe to keep showing as it goes.
    var lastPull by remember { mutableStateOf<Grip?>(null) }
    val loupe = rememberLoupeAppearance(pulling != null, enter = MaterialTheme.motionScheme.fastSpatialSpec())
    val picture = remember(size, image) { fitRect(image.width, image.height, size) }
    val accent = MaterialTheme.colorScheme.primary
    val label = stringResource(Res.string.viewer_area)
    Column(
        Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(Res.string.viewer_area_hint),
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp),
        )
        // The margin leaves room to take hold of a frame at the picture's very edge.
        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = label }
                    .onSizeChanged { size = it }
                    .pointerInput(picture) {
                        var grip: Grip? = null
                        detectDragGestures(
                            onDragStart = { at ->
                                grip = gripAt(area.on(picture), at, reach = 32.dp.toPx())
                                touch = at
                                // Moving the whole frame needs no closer look; pulling an edge does.
                                pulling = grip?.takeIf { !(it.left && it.right) }
                                pulling?.let { lastPull = it }
                            },
                            onDragEnd = { grip = null; pulling = null },
                            onDragCancel = { grip = null; pulling = null },
                        ) { change, by ->
                            val held = grip
                            touch = change.position
                            if (held != null && !picture.isEmpty) {
                                change.consume()
                                area = area.dragged(held, Offset(by.x / picture.width, by.y / picture.height))
                            }
                        }
                    },
            ) {
                if (picture.isEmpty) return@Canvas
                drawImage(
                    image,
                    dstOffset = IntOffset(picture.left.toInt(), picture.top.toInt()),
                    dstSize = IntSize(picture.width.toInt(), picture.height.toInt()),
                )
                val frame = area.on(picture)
                drawArea(picture, frame, dim = 0.6f, line = accent)
                for (corner in listOf(frame.topLeft, frame.topRight, frame.bottomLeft, frame.bottomRight)) {
                    drawCircle(Color.White, radius = 10.dp.toPx(), center = corner)
                    drawCircle(accent, radius = 7.dp.toPx(), center = corner)
                }
                val shown = loupe.value
                val held = pulling ?: lastPull
                if (shown > 0.01f && held != null) drawAreaLoupe(image, picture, frame, held, touch, shown, accent)
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
            if (byHand) TextButton(onClick = { onChoose(null) }) { Text(stringResource(Res.string.viewer_area_auto)) }
            TextButton(onClick = { onChoose(Region.Whole) }) { Text(stringResource(Res.string.viewer_whole_image)) }
            Button(onClick = { onChoose(area) }) { Text(stringResource(Res.string.viewer_area_read)) }
        }
    }
}
