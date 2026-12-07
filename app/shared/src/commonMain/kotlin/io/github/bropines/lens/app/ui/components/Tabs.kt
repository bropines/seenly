package io.github.bropines.lens.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * The experimental look: a choice between a few values as a row of tabs instead of chips
 * (Settings → Appearance). Provided by LensApp from the settings.
 */
val LocalTabs = staticCompositionLocalOf { false }

/**
 * Mutually exclusive values as tabs under a sliding indicator. Up to three short ones share the
 * width; more scroll sideways. [trailing] stands after them, in the same row.
 */
@Composable
fun <T> ChoiceTabs(
    options: List<Pair<T, String>>,
    selected: T,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
    onSelect: (T) -> Unit,
) {
    val index = options.indexOfFirst { it.first == selected }.coerceAtLeast(0)
    val tap = rememberTap()
    val tabs: @Composable () -> Unit = {
        options.forEach { (value, label) ->
            Tab(
                selected = value == selected,
                onClick = { if (value != selected) tap(); onSelect(value) },
                text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                selectedContentColor = MaterialTheme.colorScheme.primary,
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (options.size <= 3 && options.all { it.second.length <= 14 }) {
            SecondaryTabRow(index, Modifier.weight(1f), containerColor = Color.Transparent, tabs = tabs)
        } else {
            SecondaryScrollableTabRow(index, Modifier.weight(1f), containerColor = Color.Transparent, edgePadding = 0.dp, tabs = tabs)
        }
        trailing()
    }
}
