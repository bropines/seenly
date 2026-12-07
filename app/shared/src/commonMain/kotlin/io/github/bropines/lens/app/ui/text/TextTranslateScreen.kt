package io.github.bropines.lens.app.ui.text

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.bropines.lens.app.data.usefulSourceRomanisation
import io.github.bropines.lens.app.data.usefulTargetRomanisation
import io.github.bropines.lens.app.platform.PlatformServices
import io.github.bropines.lens.app.resources.*
import io.github.bropines.lens.app.ui.asString
import io.github.bropines.lens.app.ui.components.ChoiceTabs
import io.github.bropines.lens.app.ui.components.CopyIcon
import io.github.bropines.lens.app.ui.components.LanguageBar
import io.github.bropines.lens.app.ui.components.LocalTabs
import io.github.bropines.lens.app.ui.components.ScrambleText
import io.github.bropines.lens.app.ui.components.isWide
import io.github.bropines.lens.app.ui.components.rememberCopyFlash
import io.github.bropines.lens.app.ui.components.rememberTap
import io.github.bropines.lens.translate.PipelineResult
import org.jetbrains.compose.resources.stringResource

private const val AUTO = "\u0000auto"
private const val COMPARE = "\u0000compare"

/**
 * Typed or pasted text into another language. Upright, everything to touch is at the bottom,
 * nearest the thumb: the engine, the languages, the text; the translation sits right above them,
 * and only it scrolls. "Compare" asks every enabled engine at once, a card each.
 */
@Composable
fun TextTranslateScreen(vm: TextTranslateViewModel, services: PlatformServices, onBack: (() -> Unit)?) {
    val state by vm.state.collectAsState()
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
            val controls: @Composable ColumnScope.() -> Unit = {
                EngineChoice(vm, state)
                LanguageBar(
                    source = state.source,
                    target = state.target,
                    onSource = vm::setSource,
                    onTarget = vm::setTarget,
                    detected = state.result?.translation?.detectedSource,
                    actualTarget = state.swappedTo,
                )
                OutlinedTextField(
                    value = state.input,
                    onValueChange = vm::setInput,
                    placeholder = { Text(stringResource(Res.string.text_input_hint)) },
                    trailingIcon = if (state.input.isNotEmpty()) {
                        { IconButton(onClick = { vm.setInput("") }) { Icon(Icons.Rounded.Clear, stringResource(Res.string.clear)) } }
                    } else null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp, max = 220.dp),
                    shape = MaterialTheme.shapes.large,
                )
            }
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
                    ) { Output(vm, state, services) }
                }
            } else {
                Column(Modifier.fillMaxSize()) {
                    // The translation right above the controls; it alone scrolls.
                    Column(
                        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.Bottom),
                    ) { Output(vm, state, services) }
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

/** Which engine: the user's order with fail-over, all of them side by side, or one picked for this text. */
@Composable
private fun EngineChoice(vm: TextTranslateViewModel, state: TextTranslateState) {
    val engines = vm.translator.enabled()
    val options = buildList {
        add(AUTO to stringResource(Res.string.auto))
        if (engines.size > 1) add(COMPARE to stringResource(Res.string.text_compare))
        engines.forEach { add(it.id to it.name) }
    }
    val selected = when {
        state.compare -> COMPARE
        else -> state.engine ?: AUTO
    }
    fun pick(id: String) = when (id) {
        AUTO -> vm.setEngine(null)
        COMPARE -> vm.setCompare()
        else -> vm.setEngine(id)
    }
    if (LocalTabs.current) {
        ChoiceTabs(options, selected) { pick(it) }
    } else {
        val tap = rememberTap()
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (id, label) ->
                FilterChip(selected = id == selected, onClick = { tap(); pick(id) }, label = { Text(label) })
            }
        }
    }
}

@Composable
private fun Output(vm: TextTranslateViewModel, state: TextTranslateState, services: PlatformServices) {
    if (state.input.isBlank()) {
        Text(
            stringResource(Res.string.text_empty_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 24.dp),
        )
        return
    }
    if (state.compare) {
        // One card per engine, in the user's order, each as soon as it answers.
        state.outcomes.forEach { outcome ->
            val result = outcome.result
            TranslationCard(
                engine = vm.translator.nameOf(outcome.engineId),
                text = result?.translation?.text,
                romanisation = result?.translation?.usefulTargetRomanisation(outcome.swappedTo ?: state.target),
                loading = outcome.loading,
                error = outcome.error?.asString(),
                services = services,
                primary = false,
            )
        }
        state.result?.let { Extras(it) }
        return
    }
    if (state.loading) LinearWavyProgressIndicator(Modifier.fillMaxWidth())
    state.error?.let { Text(it.asString(), color = MaterialTheme.colorScheme.error) }
    val pipeline = state.result ?: return
    val engine = vm.translator.nameOf(pipeline.engineId).let { name ->
        if (pipeline.failures.any { !it.skipped }) stringResource(Res.string.text_others_failed, name) else name
    }
    TranslationCard(
        engine = engine,
        text = pipeline.translation.text,
        romanisation = pipeline.translation.usefulTargetRomanisation(state.swappedTo ?: state.target),
        loading = false,
        error = null,
        services = services,
        primary = true,
    )
    Extras(pipeline)
}

/** One translation: the text, selectable, its romanisation, the engine's name, copy and share. */
@Composable
private fun TranslationCard(
    engine: String,
    text: String?,
    romanisation: String?,
    loading: Boolean,
    error: String?,
    services: PlatformServices,
    primary: Boolean,
) {
    val container = if (primary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh
    val content = if (primary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    Card(
        colors = CardDefaults.cardColors(containerColor = container, contentColor = content),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when {
                loading -> LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                error != null -> Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                text != null -> SelectionContainer {
                    ScrambleText(text, style = if (primary) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge)
                }
            }
            romanisation?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = content.copy(alpha = 0.7f))
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(engine, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = 0.7f), modifier = Modifier.weight(1f))
                if (text != null && !loading) {
                    val copy = rememberCopyFlash()
                    IconButton(onClick = { services.copyText(text); copy.flash() }) { CopyIcon(copy.on, stringResource(Res.string.copy)) }
                    IconButton(onClick = { services.shareText(text) }) { Icon(Icons.Rounded.Share, stringResource(Res.string.share)) }
                }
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
        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    result.alternatives.takeIf { it.isNotEmpty() }?.let { alts ->
        Text(stringResource(Res.string.text_more_variants, alts.take(4).joinToString(" · ")), style = MaterialTheme.typography.bodyMedium)
    }
    result.dictionary.forEach { entry ->
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                listOfNotNull(entry.partOfSpeech, entry.transcription?.let { "[$it]" }).joinToString(" "),
                style = MaterialTheme.typography.titleSmall,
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


