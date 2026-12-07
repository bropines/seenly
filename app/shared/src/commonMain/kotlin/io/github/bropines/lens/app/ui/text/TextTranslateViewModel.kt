package io.github.bropines.lens.app.ui.text

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.bropines.lens.app.data.SettingsRepository
import io.github.bropines.lens.app.data.TextTranslator
import io.github.bropines.lens.app.data.RecentTranslation
import io.github.bropines.lens.app.data.with
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import io.github.bropines.lens.app.resources.*
import io.github.bropines.lens.app.ui.UiText
import io.github.bropines.lens.app.ui.uiText
import io.github.bropines.lens.translate.ErrorCode
import io.github.bropines.lens.translate.PipelineResult
import io.github.bropines.lens.translate.TranslationException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One engine's answer in the side-by-side comparison: still coming, a translation, or why not. */
data class EngineOutcome(
    val engineId: String,
    val loading: Boolean = true,
    val result: PipelineResult? = null,
    val swappedTo: String? = null,
    val error: UiText? = null,
)

data class TextTranslateState(
    val input: String = "",
    val source: String? = null,
    val target: String = "ru",
    /** The engine picked for this text, or null for the user's order with fail-over. */
    val engine: String? = null,
    /** Every enabled engine at once, one card each, instead of one answer. */
    val compare: Boolean = false,
    val loading: Boolean = false,
    val result: PipelineResult? = null,
    /** The language [result] is in, when the second language took over from [target]. */
    val swappedTo: String? = null,
    val error: UiText? = null,
    /** With [compare]: each enabled engine's answer, in the user's order. */
    val outcomes: List<EngineOutcome> = emptyList(),
)

/** Translates as you type, after a short pause, and keeps only the latest request. */
@OptIn(FlowPreview::class, kotlinx.coroutines.DelicateCoroutinesApi::class)
class TextTranslateViewModel(
    val translator: TextTranslator,
    private val settings: SettingsRepository,
    initial: String,
) : ViewModel() {
    private val _state = MutableStateFlow(TextTranslateState(input = initial))
    val state: StateFlow<TextTranslateState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val s = settings.settings.first()
            _state.update { it.copy(target = s.targetLanguage, source = s.sourceLanguage) }
            _state
                .map { listOf(it.input, it.source, it.target, it.engine, it.compare) }
                .distinctUntilChanged()
                .debounce(450)
                .collectLatest { translate() }
        }
    }

    /** The latest translations, newest first, for the empty field. */
    val recent: StateFlow<List<RecentTranslation>> = settings.settings
        .map { it.recentTranslations }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun setInput(text: String) {
        // Starting over: what was there before goes into Recent first.
        if (text.isBlank()) keep()
        _state.update { it.copy(input = text) }
    }

    /** Puts a recent translation back: its text, its languages, and (soon) its translation. */
    fun restore(entry: RecentTranslation) = _state.update {
        it.copy(input = entry.input, source = entry.source, target = entry.target, swappedTo = null)
    }

    /**
     * Back the other way: the translation becomes the text and the languages swap, the way one
     * checks a translation or answers in the other language.
     */
    fun reverse(text: String) {
        keep()
        _state.update { s ->
            val from = s.result?.translation?.detectedSource ?: s.source
            s.copy(input = text, source = s.swappedTo ?: s.target, target = from ?: s.target, swappedTo = null)
        }
    }

    /** The translation on screen, into Recent: on copy, share, clear and when the screen goes. */
    fun keep() {
        val s = _state.value
        val text = s.result?.translation?.text ?: return
        if (s.input.isBlank()) return
        val entry = RecentTranslation(s.input.trim(), text, s.source, s.swappedTo ?: s.target)
        viewModelScope.launch { settings.update { it.copy(recentTranslations = it.recentTranslations.with(entry)) } }
    }

    fun forget(entry: RecentTranslation) {
        viewModelScope.launch { settings.update { it.copy(recentTranslations = it.recentTranslations - entry) } }
    }

    override fun onCleared() {
        // The scope is going: write straight through what can still be written.
        val s = _state.value
        val text = s.result?.translation?.text
        if (text != null && s.input.isNotBlank()) {
            val entry = RecentTranslation(s.input.trim(), text, s.source, s.swappedTo ?: s.target)
            kotlinx.coroutines.GlobalScope.launch { settings.update { it.copy(recentTranslations = it.recentTranslations.with(entry)) } }
        }
        super.onCleared()
    }
    // What the last result was swapped to no longer holds for another pair.
    fun setSource(code: String?) = _state.update { it.copy(source = code, swappedTo = null) }
    fun setTarget(code: String) = _state.update { it.copy(target = code, swappedTo = null) }
    fun setEngine(id: String?) = _state.update { it.copy(engine = id, compare = false) }
    fun setCompare() = _state.update { it.copy(compare = true, engine = null) }

    private suspend fun translate() {
        val s = _state.value
        if (s.input.isBlank()) {
            _state.update { it.copy(result = null, swappedTo = null, error = null, loading = false, outcomes = emptyList()) }
            return
        }
        if (s.compare) return compare(s)
        _state.update { it.copy(loading = true, error = null, outcomes = emptyList()) }
        try {
            // A dictionary only for short input: engines return one just for words and short phrases.
            val done = translator.translateTo(s.input, s.target, s.source, s.engine, dictionary = s.input.length <= 40)
            _state.update { it.copy(result = done.result, swappedTo = done.target.takeIf { t -> t != s.target }, loading = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: TranslationException) {
            _state.update { it.copy(loading = false, error = describe(e)) }
        } catch (e: Exception) {
            _state.update { it.copy(loading = false, error = e.message?.let(UiText::Plain) ?: uiText(Res.string.error_translation)) }
        }
    }

    /**
     * Every enabled engine at once, each into its own card as soon as it answers; the first
     * answer also fills [TextTranslateState.result], for the detected language and the dictionary.
     */
    private suspend fun compare(s: TextTranslateState) {
        val engines = translator.enabled().map { it.id }
        _state.update { it.copy(loading = true, error = null, result = null, outcomes = engines.map { id -> EngineOutcome(id) }) }
        fun put(outcome: EngineOutcome) = _state.update { state ->
            val first = state.result ?: outcome.result
            state.copy(
                outcomes = state.outcomes.map { if (it.engineId == outcome.engineId) outcome else it },
                result = first,
                swappedTo = if (state.result == null && outcome.result != null) outcome.swappedTo else state.swappedTo,
            )
        }
        coroutineScope {
            for (id in engines) {
                launch {
                    val outcome = try {
                        val done = translator.translateTo(s.input, s.target, s.source, id, dictionary = s.input.length <= 40)
                        EngineOutcome(id, loading = false, result = done.result, swappedTo = done.target.takeIf { t -> t != s.target })
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: TranslationException) {
                        EngineOutcome(id, loading = false, error = describe(e))
                    } catch (e: Exception) {
                        EngineOutcome(id, loading = false, error = e.message?.let(UiText::Plain) ?: uiText(Res.string.error_translation))
                    }
                    put(outcome)
                }
            }
        }
        _state.update { it.copy(loading = false) }
    }

    private fun describe(e: TranslationException): UiText = when (e.code) {
        ErrorCode.SameLanguage -> uiText(Res.string.error_same_language)
        ErrorCode.MissingCredential -> uiText(Res.string.error_missing_key, translator.nameOf(e.engineId.orEmpty()))
        ErrorCode.RateLimited -> uiText(Res.string.error_rate_limited)
        else -> uiText(Res.string.error_not_translated, e.message.orEmpty())
    }
}
