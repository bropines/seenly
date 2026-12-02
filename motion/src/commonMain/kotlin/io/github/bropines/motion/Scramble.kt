package io.github.bropines.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.random.Random

/**
 * [text] as it should be shown this frame: new text arrives by settling out
 * of a shuffle of its own letters, left to right, instead of snapping in, the
 * way a translation comes "decoded". Hand the result to any `Text`.
 *
 * The shuffle draws from the text itself, so Cyrillic stays Cyrillic and kana
 * kana; spaces and line breaks never move. Short texts settle sooner: the
 * whole takes up to [durationMillis]. The same text again does not replay.
 */
@Composable
public fun rememberScrambledText(text: String, durationMillis: Int = 520): String {
    val progress = remember { Animatable(1f) }
    var shown by remember { mutableStateOf(text) }
    LaunchedEffect(text) {
        val pool = text.filter { !it.isWhitespace() }
        if (pool.isEmpty()) {
            shown = text
            return@LaunchedEffect
        }
        val random = Random(text.hashCode())
        progress.snapTo(0f)
        val duration = (durationMillis * minOf(1f, 0.45f + text.length / 80f)).toInt()
        progress.animateTo(1f, tween(duration, easing = LinearEasing)) {
            shown = scrambled(text, pool, value, random)
        }
        shown = text
    }
    return if (progress.value >= 1f) text else shown
}

/**
 * [text] with the share [settled] of it, from the start, in place, and every
 * other letter replaced by one drawn from [pool]; whitespace stays.
 */
public fun scrambled(text: String, pool: String, settled: Float, random: Random): String {
    if (settled >= 1f || pool.isEmpty()) return text
    val upTo = (text.length * settled.coerceAtLeast(0f)).toInt()
    return buildString(text.length) {
        for ((i, c) in text.withIndex()) {
            append(if (i < upTo || c.isWhitespace()) c else pool[random.nextInt(pool.length)])
        }
    }
}
