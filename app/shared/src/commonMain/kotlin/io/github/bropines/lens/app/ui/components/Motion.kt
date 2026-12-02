package io.github.bropines.lens.app.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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

/** A translation that arrives by settling out of a shuffle of its own letters. */
@Composable
fun ScrambleText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    Text(rememberScrambledText(text), style = style, modifier = modifier)
}
