package io.github.bropines.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.delay

/**
 * A short "done" moment for a button: [flash] it after the action (a copy, a
 * save) and [on] stays true for a moment, for [PopSwap] to show a tick.
 * Flashing again while it is on starts the moment afresh.
 */
@Stable
public class Flash internal constructor() {
    internal var shots by mutableIntStateOf(0)

    /** Whether the moment is on. */
    public var on: Boolean by mutableStateOf(false)
        internal set

    public fun flash() {
        shots++
    }
}

/**
 * A [Flash] that stays on for [holdMillis], with a confirming tap of the
 * haptics as it comes on unless [haptic] is false.
 */
@Composable
public fun rememberFlash(holdMillis: Long = 1400, haptic: Boolean = true): Flash {
    val flash = remember { Flash() }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(flash.shots) {
        if (flash.shots == 0) return@LaunchedEffect
        flash.on = true
        if (haptic) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(holdMillis)
        flash.on = false
    }
    return flash
}

/**
 * [idle] while [swapped] is false, [swapped] content while true: the new one
 * pops in with a little overshoot as the old one shrinks away. Made for an
 * icon that turns into a tick, e.g. copy → done.
 */
@Composable
public fun PopSwap(
    swapped: Boolean,
    modifier: Modifier = Modifier,
    /** How the new content scales in: give a Material theme's fast spatial spring to follow it. */
    pop: FiniteAnimationSpec<Float> = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
    /** How content fades in and out: a theme's fast effects spring, say. */
    fade: FiniteAnimationSpec<Float> = tween(90),
    idle: @Composable () -> Unit,
    done: @Composable () -> Unit,
) {
    AnimatedContent(
        targetState = swapped,
        transitionSpec = {
            (scaleIn(pop, initialScale = 0.4f) + fadeIn(fade)) togetherWith
                (scaleOut(fade, targetScale = 0.6f) + fadeOut(fade))
        },
        modifier = modifier,
        label = "pop swap",
    ) { on -> if (on) done() else idle() }
}
