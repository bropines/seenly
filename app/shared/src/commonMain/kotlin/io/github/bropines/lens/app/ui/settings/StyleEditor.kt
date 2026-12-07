package io.github.bropines.lens.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BorderStyle
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatColorFill
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.bropines.lens.app.data.AppSettings
import io.github.bropines.lens.app.data.EraseChoice
import io.github.bropines.lens.app.data.FontChoice
import io.github.bropines.lens.app.data.OutlineChoice
import io.github.bropines.lens.app.data.OverlayPrefs
import io.github.bropines.lens.app.data.ReadingLayout
import io.github.bropines.lens.app.data.StylePreset
import io.github.bropines.lens.app.resources.*
import io.github.bropines.lens.app.ui.components.rememberTap
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The overlay's look edited over the picture itself, for manga and the like: a sheet that leaves
 * the page in view and undimmed, so every change shows on it at once. The layout, font, size,
 * outline, how the original is covered, the text's and the cover's colours, and named presets to
 * save the lot and put it back with a tap. Changes are the settings themselves: they hold for
 * every picture until changed again.
 */
@Composable
fun StyleEditorSheet(
    settings: AppSettings,
    update: (transform: (AppSettings) -> AppSettings) -> Unit,
    onDismiss: () -> Unit,
    /**
     * The page being styled, drawn with the current look: it rides at the top of the sheet, so
     * the picture comes along wherever the sheet is pulled and never hides under it.
     */
    preview: (@Composable () -> Unit)? = null,
) {
    val o = settings.overlay
    fun overlay(transform: (OverlayPrefs) -> OverlayPrefs) = update { it.copy(overlay = transform(it.overlay)) }
    val auto = stringResource(Res.string.auto)
    var naming by remember { mutableStateOf(false) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false),
        // The page stays as bright as it is: it is what the changes are judged on.
        scrimColor = Color.Transparent,
    ) {
        if (preview != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .padding(horizontal = 16.dp)
                    .clip(MaterialTheme.shapes.large)
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) { preview() }
        }
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                stringResource(Res.string.style_editor),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp),
            )
            // Presets first: the quickest way to a look already made.
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tap = rememberTap()
                settings.stylePresets.forEach { preset ->
                    val current = preset.overlay == o && preset.layout == settings.readingLayout
                    InputChip(
                        selected = current,
                        onClick = { tap(); update { it.copy(overlay = preset.overlay, readingLayout = preset.layout) } },
                        label = { Text(preset.name, maxLines = 1) },
                        trailingIcon = {
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = stringResource(Res.string.style_preset_delete, preset.name),
                                modifier = Modifier.size(18.dp).clickable { update { it.copy(stylePresets = it.stylePresets - preset) } },
                            )
                        },
                        shape = MaterialTheme.shapes.small,
                    )
                }
                AssistChip(
                    onClick = { naming = true },
                    label = { Text(stringResource(Res.string.style_preset_save)) },
                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    shape = MaterialTheme.shapes.small,
                )
                AssistChip(
                    onClick = { update { it.copy(overlay = OverlayPrefs(), readingLayout = ReadingLayout.Auto) } },
                    label = { Text(stringResource(Res.string.style_reset)) },
                    leadingIcon = { Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    shape = MaterialTheme.shapes.small,
                )
            }
            ChipChoice(
                layoutIcon(settings.readingLayout), stringResource(Res.string.settings_layout),
                ReadingLayout.entries.map { it to layoutLabel(it) },
                settings.readingLayout,
            ) { v -> update { it.copy(readingLayout = v) } }
            ChipChoice(
                Icons.Rounded.FontDownload, stringResource(Res.string.style_font),
                listOf(
                    FontChoice.System to stringResource(Res.string.font_system),
                    FontChoice.Sans to "Sans",
                    FontChoice.Serif to "Serif",
                    FontChoice.Mono to stringResource(Res.string.font_mono),
                ),
                o.font,
            ) { v -> overlay { it.copy(font = v) } }
            SliderSetting(
                Icons.Rounded.FormatSize, stringResource(Res.string.style_text_size), "${(o.textScale * 100).roundToInt()}%",
                value = o.textScale, range = 0.7f..1.3f, steps = 11,
            ) { v -> overlay { it.copy(textScale = (v * 20).roundToInt() / 20f) } }
            ChipChoice(
                Icons.Rounded.BorderStyle, stringResource(Res.string.style_outline),
                listOf(
                    OutlineChoice.Auto to auto,
                    OutlineChoice.None to stringResource(Res.string.outline_none),
                    OutlineChoice.Thin to stringResource(Res.string.outline_thin),
                    OutlineChoice.Bold to stringResource(Res.string.outline_bold),
                ),
                o.outline,
            ) { v -> overlay { it.copy(outline = v) } }
            ChipChoice(
                Icons.Rounded.AutoFixHigh, stringResource(Res.string.style_erase),
                listOf(EraseChoice.Auto to auto, EraseChoice.Patch to stringResource(Res.string.erase_patch), EraseChoice.Fill to stringResource(Res.string.erase_fill)),
                o.erase,
            ) { v -> overlay { it.copy(erase = v) } }
            ColourRow(Icons.Rounded.FormatColorText, stringResource(Res.string.style_text_colour), o.textColor, TextColours) { c ->
                overlay { it.copy(textColor = c) }
            }
            ColourRow(Icons.Rounded.FormatColorFill, stringResource(Res.string.style_fill_colour), o.fillColor, FillColours) { c ->
                overlay { it.copy(fillColor = c) }
            }
        }
    }
    if (naming) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { naming = false },
            title = { Text(stringResource(Res.string.style_preset_save)) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(32) },
                    placeholder = { Text(stringResource(Res.string.style_preset_name_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val preset = StylePreset(name.trim(), settings.readingLayout, settings.overlay)
                        // A name used again replaces that preset.
                        update { s -> s.copy(stylePresets = s.stylePresets.filter { it.name != preset.name } + preset) }
                        naming = false
                    },
                ) { Text(stringResource(Res.string.style_save)) }
            },
            dismissButton = { TextButton(onClick = { naming = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

private val TextColours = listOf(Color.Black, Color.White, Color(0xFF1A237E), Color(0xFFB71C1C), Color(0xFF1B5E20), Color(0xFFFFEB3B))
private val FillColours = listOf(Color.White, Color.Black, Color(0xFFFFF8E1), Color(0xFFE3F2FD), Color(0xFFF1F8E9), Color(0xFF424242))

/** "Auto" and a few swatches; the chosen one carries a tick. */
@Composable
private fun ColourRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: Int?, colours: List<Color>, onPick: (Int?) -> Unit) {
    val tap = rememberTap()
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            SettingIcon(icon)
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()).padding(start = 72.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val outline = MaterialTheme.colorScheme.outline
            Box(
                Modifier.size(36.dp).border(2.dp, if (value == null) MaterialTheme.colorScheme.primary else outline, CircleShape)
                    .clickable { tap(); onPick(null) },
                contentAlignment = Alignment.Center,
            ) { Text("A", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface) }
            colours.forEach { colour ->
                val argb = colour.toArgb()
                val chosen = value == argb
                Box(
                    Modifier.size(36.dp).background(colour, CircleShape)
                        .border(if (chosen) 3.dp else 1.dp, if (chosen) MaterialTheme.colorScheme.primary else outline, CircleShape)
                        .clickable { tap(); onPick(argb) },
                    contentAlignment = Alignment.Center,
                ) {
                    if (chosen) Icon(Icons.Rounded.Check, contentDescription = null, tint = if (colour.luminanceIsLight()) Color.Black else Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

private fun Color.luminanceIsLight(): Boolean = (0.299 * red + 0.587 * green + 0.114 * blue) > 0.6
