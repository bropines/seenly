@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package io.github.bropines.lens.app.ui.text

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.bropines.lens.app.data.RecentTranslation
import io.github.bropines.lens.app.data.usefulSourceRomanisation
import io.github.bropines.lens.app.data.usefulTargetRomanisation
import io.github.bropines.lens.app.platform.PlatformServices
import io.github.bropines.lens.app.resources.*
import io.github.bropines.lens.app.ui.asString
import io.github.bropines.lens.app.ui.components.ChoiceTabs
import io.github.bropines.lens.app.ui.components.CopyIcon
import io.github.bropines.lens.app.ui.components.LanguageBar
import io.github.bropines.lens.app.ui.components.ScrambleText
import io.github.bropines.lens.app.ui.components.isWide
import io.github.bropines.lens.app.ui.components.languageName
import io.github.bropines.lens.app.ui.components.rememberCopyFlash
import io.github.bropines.lens.app.ui.components.rememberTap
import io.github.bropines.lens.translate.PipelineResult
import org.jetbrains.compose.resources.stringResource

private const val AUTO = "\u0000auto"
private const val COMPARE = "\u0000compare"

/**
 * Typed or pasted text into another language. Upright, everything to touch is at the bottom, by
 * the thumb: the engine, the languages and the text with paste and clear; the translation sits
 * right above them and only it scrolls. A translation can be copied, shared, or sent back the
 * other way; "Compare" asks every enabled engine at once. With the field empty, the latest
 * translations wait under Recent.
 */
@Composable
fun TextTranslateScreen(vm: TextTranslateViewModel, services: PlatformServices, onBack: (() -> Unit)?) {
    val state by vm.state.collectAsState()
    val recent by vm.recent.collectAsState()
    Scaffold(
        contentWindowInsets = if (onBack == null) WindowInsets(0) else ScaffoldDefaults.contentWindowInsets,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.text_translation)) },
                navigationIcon = { if (onBack != null) IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(Res.string.back)) } },
            )
        },
    ) { padding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(padding).imePadding()) {
            val controls: @Composable ColumnScope.() -> Unit = { Controls(vm, state) }
            val output: @Composable ColumnScope.() -> Unit = { Output(vm, state, recent, services) }
            if (isWide()) {
                // Turned: the text and its controls on the left, the translations on the right.
                Row(Modifier.fillMaxSize().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
                        content = controls,
                    )
                    Column(
                        Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        content = output,
                    )
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    // The translation right above the controls; it alone scrolls.
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
                        content = output,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.extraLarge.copy(bottomStart = MaterialTheme.shapes.extraSmall.bottomStart, bottomEnd = MaterialTheme.shapes.extraSmall.bottomEnd),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(12.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp), content = controls)
                    }
                }
            }
        }
    }
}

/** The engine, the languages, and the text with its paste, clear and length. */
@Composable
private fun ColumnScope.Controls(vm: TextTranslateViewModel, state: TextTranslateState) {
    EngineChoice(vm, state)
    LanguageBar(
        source = state.source,
        target = state.target,
        onSource = vm::setSource,
        onTarget = vm::setTarget,
        detected = state.result?.translation?.detectedSource,
        actualTarget = state.swappedTo,
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            TextField(
                value = state.input,
                onValueChange = vm::setInput,
                placeholder = { Text(stringResource(Res.string.text_input_hint), style = MaterialTheme.typography.titleMedium) },
                textStyle = MaterialTheme.typography.titleMedium,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp, max = 200.dp),
            )
            Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                @Suppress("DEPRECATION")
                val clipboard = LocalClipboardManager.current
                val tap = rememberTap()
                TextButton(onClick = {
                    tap()
                    clipboard.getText()?.text?.takeIf { it.isNotBlank() }?.let { pasted ->
                        vm.setInput(if (state.input.isBlank()) pasted else state.input + pasted)
                    }
                }) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(Res.string.text_paste))
                }
                AnimatedVisibility(state.input.isNotEmpty(), enter = fadeIn(), exit = fadeOut()) {
                    IconButton(onClick = { tap(); vm.setInput("") }) { Icon(Icons.Rounded.Close, stringResource(Res.string.clear)) }
                }
                Spacer(Modifier.weight(1f))
                if (state.input.isNotEmpty()) {
                    Text(
                        state.input.length.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Which engine: the user's order with fail-over, all of them side by side, or one picked for this text. */
@Composable
private fun EngineChoice(vm: TextTranslateViewModel, state: TextTranslateState) {
    val engines = vm.translator.enabled()
    if (engines.isEmpty()) return
    val options = buildList {
        add(AUTO to stringResource(Res.string.auto))
        engines.forEach { add(it.id to it.name) }
    }
    // Comparing is another way of working, not one more engine: a button of its own beside the
    // engines. While it is on, the engines are dimmed; picking one turns it off.
    val trackAlpha by animateFloatAsState(if (state.compare) 0.45f else 1f)
    val tap = rememberTap()
    ChoiceTabs(
        options,
        if (state.compare) COMPARE else state.engine ?: AUTO,
        modifier = Modifier,
        height = 38.dp,
        trackModifier = Modifier.graphicsLayer { alpha = trackAlpha },
        trailing = {
            if (engines.size > 1) {
                ToggleButton(
                    checked = state.compare,
                    onCheckedChange = { on -> tap(); if (on) vm.setCompare() else vm.setEngine(null) },
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.height(38.dp),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(Res.string.text_compare), maxLines = 1)
                }
            }
        },
    ) { id ->
        when (id) {
            AUTO -> vm.setEngine(null)
            else -> vm.setEngine(id)
        }
    }
    if (state.compare) {
        Text(
            stringResource(Res.string.text_compare_on, engines.size),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@Composable
private fun ColumnScope.Output(vm: TextTranslateViewModel, state: TextTranslateState, recent: List<RecentTranslation>, services: PlatformServices) {
    if (state.input.isBlank()) {
        Recent(recent, vm)
        return
    }
    AnimatedVisibility(state.loading && !state.compare, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        LinearWavyProgressIndicator(Modifier.fillMaxWidth())
    }
    if (state.compare) {
        // One card per engine, in the user's order, each as soon as it answers.
        state.outcomes.forEach { outcome ->
            val result = outcome.result
            TranslationCard(
                header = vm.translator.nameOf(outcome.engineId),
                text = result?.translation?.text,
                romanisation = result?.translation?.usefulTargetRomanisation(outcome.swappedTo ?: state.target),
                loading = outcome.loading,
                error = outcome.error?.asString(),
                services = services,
                primary = false,
                onKeep = vm::keep,
                onReverse = vm::reverse,
            )
        }
        state.result?.let { Extras(it) }
        return
    }
    state.error?.let {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(it.asString(), color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(16.dp)) }
    }
    val pipeline = state.result ?: return
    val engine = vm.translator.nameOf(pipeline.engineId).let { name ->
        if (pipeline.failures.any { !it.skipped }) stringResource(Res.string.text_others_failed, name) else name
    }
    TranslationCard(
        header = languageName(state.swappedTo ?: state.target) + " · " + engine,
        text = pipeline.translation.text,
        romanisation = pipeline.translation.usefulTargetRomanisation(state.swappedTo ?: state.target),
        loading = false,
        error = null,
        services = services,
        primary = true,
        onKeep = vm::keep,
        onReverse = vm::reverse,
    )
    Extras(pipeline)
}

/** One translation: who made it, the text (selectable), its romanisation, and what to do with it. */
@Composable
private fun TranslationCard(
    header: String,
    text: String?,
    romanisation: String?,
    loading: Boolean,
    error: String?,
    services: PlatformServices,
    primary: Boolean,
    onKeep: () -> Unit,
    onReverse: (String) -> Unit,
) {
    val container = if (primary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val content = if (primary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val tap = rememberTap()
    Card(
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 4.dp).animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())) {
            Text(header, style = MaterialTheme.typography.labelLarge, color = content.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Column(Modifier.padding(top = 8.dp, end = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                when {
                    loading -> LinearWavyProgressIndicator(Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    error != null -> Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                    text != null -> SelectionContainer {
                        ScrambleText(text, style = if (primary) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge)
                    }
                }
                romanisation?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = content.copy(alpha = 0.7f)) }
            }
            if (text != null && !loading) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                    // Back the other way: this text into the field, the languages swapped.
                    IconButton(onClick = { tap(); onReverse(text) }) { Icon(Icons.Rounded.SwapVert, stringResource(Res.string.text_reverse)) }
                    val copy = rememberCopyFlash()
                    IconButton(onClick = { services.copyText(text); copy.flash(); onKeep() }) { CopyIcon(copy.on, stringResource(Res.string.copy)) }
                    IconButton(onClick = { tap(); services.shareText(text); onKeep() }) { Icon(Icons.Rounded.Share, stringResource(Res.string.share)) }
                }
            } else {
                Spacer(Modifier.padding(bottom = 12.dp))
            }
        }
    }
}

/** What a translation brings besides itself: the source's romanisation, other wordings, the dictionary. */
@Composable
private fun Extras(pipeline: PipelineResult) {
    val result = pipeline.translation
    // Romanisation of the source (e.g. Japanese romaji); English phonetics only confuse.
    result.usefulSourceRomanisation()?.let {
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
    }
    result.alternatives.takeIf { it.isNotEmpty() }?.let { alts ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(Res.string.text_alternatives), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                alts.take(6).forEach { alt -> SuggestionChip(onClick = {}, label = { Text(alt) }, shape = MaterialTheme.shapes.small) }
            }
        }
    }
    if (result.dictionary.isNotEmpty()) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Text(stringResource(Res.string.text_dictionary), style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(start = 8.dp))
                }
                result.dictionary.forEach { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            listOfNotNull(entry.partOfSpeech, entry.transcription?.let { "[$it]" }).joinToString(" "),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        entry.terms.forEach { term ->
                            Text(
                                if (term.meanings.isEmpty()) term.text else "${term.text} — ${term.meanings.joinToString(", ")}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The latest translations while the field is empty; a tap brings one back. */
@Composable
private fun Recent(recent: List<RecentTranslation>, vm: TextTranslateViewModel) {
    if (recent.isEmpty()) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Rounded.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
            Text(
                stringResource(Res.string.text_empty_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
        Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
        Text(stringResource(Res.string.text_recent), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 8.dp))
    }
    // Oldest at the top, newest by the field.
    recent.asReversed().forEach { entry ->
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().clickable { vm.restore(entry) },
        ) {
            Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(entry.input, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(entry.translation, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box {
                    IconButton(onClick = { vm.forget(entry) }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(Res.string.text_forget), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
