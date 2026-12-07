package io.github.bropines.lens.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The experimental look: a choice between a few values as TailSocks draws it, a track with a
 * pill that slides to the chosen one, instead of chips (Settings → Appearance). Provided by
 * LensApp from the settings.
 */
val LocalTabs = staticCompositionLocalOf { false }

/** One segment: its title and, if it has one, an icon before it. */
data class TabItem(val title: String, val icon: ImageVector? = null)

/**
 * Mutually exclusive values on a track, the chosen one under a pill that slides over to it
 * (TailSocks's SlidingSegmentedChips). Up to four short ones share the width; more, or long
 * ones, scroll sideways with the chosen one kept in view. [trailing] stands after the track.
 */
@Composable
fun <T> ChoiceTabs(
    options: List<Pair<T, String>>,
    selected: T,
    modifier: Modifier = Modifier,
    icons: List<ImageVector?>? = null,
    height: Dp = 40.dp,
    /** For the track alone, not [trailing]: dimming it, say. */
    trackModifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit = {},
    onSelect: (T) -> Unit,
) {
    // A value not among the options (another mode is on) leaves the track without a pill.
    val index = options.indexOfFirst { it.first == selected }
    val items = options.mapIndexed { i, (_, title) -> TabItem(title, icons?.getOrNull(i)) }
    val tap = rememberTap()
    val pick: (Int) -> Unit = { i -> if (i != index) tap(); onSelect(options[i].first) }
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val fits = items.size <= 4 && items.all { it.title.length <= 12 }
        if (fits) {
            SlidingTabs(items, index, pick, Modifier.weight(1f).then(trackModifier), height)
        } else {
            ScrollingTabs(items, index, pick, Modifier.weight(1f).then(trackModifier), height)
        }
        trailing()
    }
}

/** Segments of equal width under one sliding pill. */
@Composable
fun SlidingTabs(items: List<TabItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, height: Dp = 40.dp) {
    val count = items.size.coerceAtLeast(1)
    BoxWithConstraints(
        modifier
            .height(height)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
    ) {
        val itemWidth = maxWidth / count
        val offset by animateDpAsState(itemWidth * selectedIndex.coerceIn(0, count - 1), MaterialTheme.motionScheme.fastSpatialSpec())
        if (selectedIndex >= 0) {
            Box(
                Modifier
                    .offset(x = offset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .padding(2.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            )
        }
        Row(Modifier.fillMaxSize()) {
            items.forEachIndexed { index, item ->
                val selected = index == selectedIndex
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(selected, remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) { TabLabel(item, selected) }
            }
        }
    }
}

/** Segments of their own width on a track that scrolls, the chosen one kept in view. */
@Composable
fun ScrollingTabs(items: List<TabItem>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, height: Dp = 40.dp) {
    // Opened on the chosen segment, so a later one does not slide across on first draw.
    val list = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
    LaunchedEffect(selectedIndex) { if (selectedIndex >= 0) list.animateScrollToItem(selectedIndex) }
    LazyRow(
        state = list,
        modifier = modifier
            .height(height)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(items.size) { index ->
            val selected = index == selectedIndex
            val container by animateColorAsState(
                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                tween(120),
            )
            Box(
                Modifier
                    .fillMaxHeight()
                    .clip(MaterialTheme.shapes.medium)
                    .background(container)
                    .selectable(selected, remember { MutableInteractionSource() }, indication = null, role = Role.Tab) { onSelect(index) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { TabLabel(items[index], selected) }
        }
    }
}

@Composable
private fun TabLabel(item: TabItem, selected: Boolean) {
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        tween(120),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (item.icon != null) Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
        Text(
            item.title,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 13.sp,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
