package io.github.bropines.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Squeezes the element to [pressedScale] while [interactionSource] is
 * pressed and lets it spring back with a little bounce when let go: a press
 * that is felt even where a ripple is hard to see. Share the interaction
 * source with the element's `clickable` or button.
 */
public fun Modifier.pressSquish(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.88f,
    /** How it goes in; quick and without overshoot by default. */
    press: FiniteAnimationSpec<Float> = spring(stiffness = Spring.StiffnessHigh),
    /** How it comes back; a theme's fast spatial spring follows Material motion. */
    release: FiniteAnimationSpec<Float> = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    LaunchedEffect(pressed) {
        if (pressed) scale.animateTo(pressedScale, press) else scale.animateTo(1f, release)
    }
    graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
