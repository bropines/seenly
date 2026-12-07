package io.github.bropines.lens.app.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bropines.lens.app.resources.Res
import io.github.bropines.lens.app.resources.help_collapse
import io.github.bropines.lens.app.resources.help_expand
import org.jetbrains.compose.resources.stringResource

/**
 * An explanation that takes [lines] lines until asked for more, as TailSocks does it: cut short
 * with an ellipsis and a small ⓘ at its end; a tap unfolds it all (the ⓘ turns into a fold
 * arrow) and folds it back. Text that fits is plain text, nothing to tap.
 *
 * Inside a row that takes taps itself (a switch, a link), pass [inClickableRow]: then only the
 * icon unfolds, and a tap on the text still belongs to the row.
 */
@Composable
fun HelpText(
    text: String,
    modifier: Modifier = Modifier,
    lines: Int = 2,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    expanded: MutableState<Boolean> = remember(text) { mutableStateOf(false) },
    inClickableRow: Boolean = false,
) {
    var cut by remember(text) { mutableStateOf(false) }
    val open = expanded.value
    val label = stringResource(if (open) Res.string.help_collapse else Res.string.help_expand)
    val source = remember { MutableInteractionSource() }
    val toggle = Modifier.clickable(
        enabled = cut || open,
        interactionSource = source,
        indication = null,
        onClickLabel = label,
        role = Role.Button,
    ) { expanded.value = !open }
    val tint = (if (color == Color.Unspecified) LocalContentColor.current else color).copy(alpha = 0.7f)
    Row(
        modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec()).then(if (inClickableRow) Modifier else toggle),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(
            text,
            style = style,
            color = color,
            maxLines = if (open) Int.MAX_VALUE else lines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!open) cut = it.hasVisualOverflow },
            modifier = Modifier.weight(1f),
        )
        if (cut || open) {
            Icon(
                if (open) Icons.Rounded.ExpandLess else Icons.Outlined.Info,
                contentDescription = if (inClickableRow) label else null,
                tint = tint,
                modifier = Modifier
                    .padding(start = 4.dp, bottom = 1.dp)
                    .then(if (inClickableRow) toggle else Modifier)
                    .size(16.dp),
            )
        }
    }
}
