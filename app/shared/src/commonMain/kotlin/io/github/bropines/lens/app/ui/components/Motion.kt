package io.github.bropines.lens.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.text.TextStyle
import io.github.bropines.motion.Flash
import io.github.bropines.motion.PopSwap
import io.github.bropines.motion.rememberFlash
import io.github.bropines.motion.rememberScrambledText

// The :motion pieces dressed in the app's Material theme: its icons, and its motion scheme's
// springs, so they move the way the rest of the app does.

/** A copy button's "copied" moment: [Flash.flash] it after copying. */
@Composable
fun rememberCopyFlash(): Flash = rememberFlash()

/** The copy icon, or a tick that pops in while [copied]. */
@Composable
fun CopyIcon(copied: Boolean, contentDescription: String?, modifier: Modifier = Modifier) {
    val motion = MaterialTheme.motionScheme
    PopSwap(
        swapped = copied,
        modifier = modifier,
        pop = motion.fastSpatialSpec(),
        fade = motion.fastEffectsSpec(),
        idle = { Icon(Icons.Rounded.ContentCopy, contentDescription) },
        done = { Icon(Icons.Rounded.Check, contentDescription) },
    )
}

/** A light buzz for a press; nothing when haptics are off in the settings (see LensApp). */
@Composable
fun rememberTap(): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return remember(haptics) { { haptics.performHapticFeedback(HapticFeedbackType.VirtualKey) } }
}

/** An icon's answer to a press: it jumps a little and bounces back. Fire with [pop]. */
@Stable
class IconPop internal constructor(private val scope: CoroutineScope, internal val scale: Animatable<Float, AnimationVector1D>) {
    fun pop() {
        scope.launch {
            scale.animateTo(1.28f, tween(70))
            scale.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 600f))
        }
    }
}

@Composable
fun rememberIconPop(): IconPop {
    val scope = rememberCoroutineScope()
    return remember { IconPop(scope, Animatable(1f)) }
}

fun Modifier.iconPop(pop: IconPop): Modifier = graphicsLayer {
    scaleX = pop.scale.value
    scaleY = pop.scale.value
}

/** A translation that arrives by settling out of a shuffle of its own letters. */
@Composable
fun ScrambleText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    Text(rememberScrambledText(text), style = style, modifier = modifier)
}
