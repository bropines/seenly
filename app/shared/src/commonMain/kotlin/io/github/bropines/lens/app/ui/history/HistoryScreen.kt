package io.github.bropines.lens.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.ui.graphics.graphicsLayer
import io.github.bropines.motion.DustSwipeToDelete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.bropines.lens.app.ui.components.languageName
import io.github.bropines.lens.app.resources.*
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import io.github.bropines.lens.app.data.history.HistoryEntry
import io.github.bropines.lens.app.data.history.HistoryRepository
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/** Every scanned picture, newest first, searchable by its original or translated text. */
@Composable
fun HistoryScreen(history: HistoryRepository, onOpen: (HistoryEntry) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val entries by remember(query) { history.entries(query) }.collectAsState(emptyList())
    var confirmClear by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.tab_history)) },
                actions = {
                    if (entries.isNotEmpty() && query.isBlank()) {
                        IconButton(onClick = { confirmClear = true }) { Icon(Icons.Rounded.DeleteSweep, contentDescription = stringResource(Res.string.history_clear)) }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.weight(1f)) {
            if (entries.isEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(Icons.Rounded.History, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        stringResource(if (query.isBlank()) Res.string.history_empty else Res.string.history_nothing_found),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            } else {
                // One column on an upright phone; two or more side by side when there is room.
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(HISTORY_COLUMN),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(entries, key = { it.id }) { entry ->
                        SwipeToDelete(onDelete = { scope.launch { history.delete(entry) } }, Modifier.animateItem()) {
                            HistoryRow(entry, onClick = { onOpen(entry) })
                        }
                    }
                }
            }
            }
            // Search at the bottom, by the dock, where the thumb already is.
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                placeholder = { Text(stringResource(Res.string.history_search)) },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth().imePadding().padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(Res.string.history_clear_title)) },
            text = { Text(stringResource(Res.string.history_clear_text)) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; scope.launch { history.clear() } }) { Text(stringResource(Res.string.clear)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

/** Pulled to the left and let go, the entry crumbles to dust and is deleted. */
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    DustSwipeToDelete(
        onDelete = onDelete,
        modifier = modifier,
        springBack = MaterialTheme.motionScheme.defaultSpatialSpec(),
        background = { swipe ->
            Box(
                Modifier.fillMaxSize().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.errorContainer).padding(end = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                // The bin grows with the pull, and a little more once letting go would delete.
                val grow by animateFloatAsState(if (swipe.armed) 1.18f else 0.75f + 0.25f * swipe.pulled.coerceIn(0f, 1f), MaterialTheme.motionScheme.fastSpatialSpec())
                Icon(
                    Icons.Rounded.Delete,
                    contentDescription = stringResource(Res.string.delete),
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.graphicsLayer { scaleX = grow; scaleY = grow },
                )
            }
        },
        content = content,
    )
}

@Composable
private fun HistoryRow(entry: HistoryEntry, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = PlatformFile(entry.imagePath),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(72.dp).clip(MaterialTheme.shapes.medium),
            )
            Column(Modifier.padding(start = 12.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    entry.translatedText.ifBlank { entry.originalText }.replace('\n', ' '),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    entry.originalText.replace('\n', ' '),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "${languageName(entry.sourceLanguage)} → ${languageName(entry.targetLanguage)} · ${ago(entry.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalTime::class)
@Composable
internal fun ago(millis: Long): String {
    val minutes = (Clock.System.now() - Instant.fromEpochMilliseconds(millis)).inWholeMinutes
    return when {
        minutes < 1 -> stringResource(Res.string.ago_now)
        minutes < 60 -> pluralStringResource(Res.plurals.ago_minutes, minutes.toInt(), minutes)
        minutes < 60 * 24 -> (minutes / 60).toInt().let { pluralStringResource(Res.plurals.ago_hours, it, it) }
        else -> (minutes / (60 * 24)).toInt().let { pluralStringResource(Res.plurals.ago_days, it, it) }
    }
}

/** The narrowest a history column gets: an upright phone has one, a turned one two. */
private val HISTORY_COLUMN = 380.dp
