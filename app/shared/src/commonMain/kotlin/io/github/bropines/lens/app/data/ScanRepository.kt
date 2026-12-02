package io.github.bropines.lens.app.data

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.AppScope
import io.github.bropines.lens.app.data.history.HistoryRepository
import io.github.bropines.lens.app.data.history.PagePlace
import io.github.bropines.lens.app.data.history.ScanStamp
import io.github.bropines.lens.app.data.history.contentHash
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.bropines.lens.app.ondevice.OnDeviceScanner
import io.github.bropines.lens.app.platform.PlatformServices
import io.github.bropines.lens.protocol.DetectedObject
import io.github.bropines.lens.protocol.LensException
import io.github.bropines.lens.protocol.PreparedImage
import io.github.bropines.lens.protocol.LensClient
import io.github.bropines.lens.protocol.LensSearchSession
import io.github.bropines.lens.protocol.SearchPageOptions
import io.github.bropines.lens.protocol.ScanOptions
import io.github.bropines.lens.protocol.ScanResult
import io.github.bropines.lens.protocol.ImagePreparer
import io.github.bropines.lens.protocol.PageFinder
import io.github.bropines.lens.protocol.Region
import io.github.bropines.lens.app.platform.quarterTurns
import io.github.bropines.lens.app.platform.rotateEncodedImage
import io.github.vinceglb.filekit.readBytes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.roundToInt

/** A scan and where it was made: by Lens, or [offline] on the device, which reads and translates less well. */
data class Scanned(
    val result: ScanResult,
    val offline: Boolean = false,
    /** The part of the picture that was read; null when all of it was. */
    val area: Region? = null,
)

/** What the viewer asks of the scanner: [ScanRepository] in the app, a stand-in in tests. */
interface PageScanner {
    fun rotation(item: GalleryItem): Int

    fun setRotation(item: GalleryItem, turns: Int)

    /** The part of [item] to send, as chosen by hand, in the picture as turned; null when the page is looked for. */
    fun area(item: GalleryItem): Region?

    /**
     * Null to look for the page again (or, with [AppSettings.onlyPage] off, to send everything),
     * [Region.Whole] to send everything. A part chosen by hand counts whatever the setting.
     */
    fun setArea(item: GalleryItem, area: Region?)

    /**
     * Scans [item] turned [rotation] quarter turns clockwise. [fresh] asks the
     * scanner again even when a result is remembered. [place] is where the page
     * sits in its folder, for history.
     */
    suspend fun scan(
        item: GalleryItem,
        settings: AppSettings,
        rotation: Int = 0,
        fresh: Boolean = false,
        place: PagePlace? = null,
    ): Scanned

    suspend fun searchSession(item: GalleryItem, settings: AppSettings, rotation: Int = 0): SearchTarget

    fun searchTextUrl(text: String): String

    /** [item]'s picture turned [rotation] quarter turns, encoded, as a search would send it. */
    suspend fun pageBytes(item: GalleryItem, rotation: Int = 0): ByteArray = item.file.readBytes()
}

/**
 * Scans images through Lens, remembering results so paging back and forth
 * never repeats a request, and joining concurrent requests for the same image.
 * A page read in an earlier session comes back from history's files, as long
 * as the file and what is asked of it are the same.
 *
 * Where the build can scan on the device (see [OnDeviceScanner]) that is the
 * fallback when Lens cannot be reached or refuses, and the only scanner when
 * the user chose never to send images out.
 */
@SingleIn(AppScope::class)
@Inject
class ScanRepository(private val lens: LensClient, private val history: HistoryRepository, services: PlatformServices) : PageScanner {
    private val log = Logger.withTag("ScanRepository")
    private val onDevice: OnDeviceScanner? = services.onDevice?.let(::OnDeviceScanner)
    private val lock = Mutex()
    /** Insertion-ordered; a hit is moved to the end, so the first key is the least recently used. */
    private val cache = LinkedHashMap<String, Scanned>()
    private var cachedBytes = 0L

    /** Scans run here, not in the viewer's scope: one caller leaving must not fail another's page. */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val flights = SharedWork<String, Scanned>(scope)
    /** Search uploads under way: the auto-search and the dots' preparation share one. */
    private val searchFlights = SharedWork<String, SearchTarget>(scope)
    /** The last few pages uploaded for search; each session's upload stays searchable for ~30 minutes. */
    private val searchTargets = LinkedHashMap<String, SearchTarget>()

    /** Clockwise quarter turns per item key, set in the viewer; kept for the app's run. */
    private val rotations = mutableMapOf<String, Int>()

    override fun rotation(item: GalleryItem): Int = rotations[item.key] ?: 0

    override fun setRotation(item: GalleryItem, turns: Int) {
        val q = quarterTurns(turns)
        // What was chosen by hand stays the same part of the picture.
        areas[item.key]?.let { area -> areas[item.key] = area.turned(q - rotation(item)) }
        if (q == 0) rotations.remove(item.key) else rotations[item.key] = q
    }

    /** What to send per item key, set in the viewer; kept for the app's run. */
    private val areas = mutableMapOf<String, Region>()

    override fun area(item: GalleryItem): Region? = areas[item.key]

    override fun setArea(item: GalleryItem, area: Region?) {
        if (area == null) areas.remove(item.key) else areas[item.key] = area
    }

    /** [item]'s bytes as uploaded: turned by [rotation] quarter turns clockwise. */
    private suspend fun uploadBytes(item: GalleryItem, rotation: Int): ByteArray = turned(item.file.readBytes(), rotation)

    override suspend fun pageBytes(item: GalleryItem, rotation: Int): ByteArray = uploadBytes(item, rotation)

    private suspend fun turned(bytes: ByteArray, rotation: Int): ByteArray =
        if (quarterTurns(rotation) == 0) bytes else withContext(Dispatchers.Default) { rotateEncodedImage(bytes, rotation) }

    /** Scans [item] turned [rotation] quarter turns clockwise, so Lens sees the page as the viewer shows it. */
    override suspend fun scan(item: GalleryItem, settings: AppSettings, rotation: Int, fresh: Boolean, place: PagePlace?): Scanned {
        val local = onDevice?.takeIf { settings.onDevice.always }
        // The two scanners give different answers for one page, so each has its own cache entry.
        val key = cacheKey(item, settings, rotation) + if (local != null) "|device" else ""
        // Read here, with the key: the choice may change while the scan is under way.
        val chosenArea = areas[item.key]
        if (!fresh) remembered(key)?.let { return it }
        return flights.run(if (fresh) "$key|fresh" else key) { load(key, item, settings, rotation, chosenArea, local, fresh, place) }
    }

    private suspend fun remembered(key: String): Scanned? = lock.withLock {
        cache.remove(key)?.also { cache[key] = it }
    }

    /** The scan itself: from history's files when this very request was answered before, else from the scanner. */
    private suspend fun load(
        key: String,
        item: GalleryItem,
        settings: AppSettings,
        rotation: Int,
        chosenArea: Region?,
        local: OnDeviceScanner?,
        fresh: Boolean,
        place: PagePlace?,
    ): Scanned {
        if (!fresh) remembered(key)?.let { return it }
        val original = item.file.readBytes()
        val turns = quarterTurns(rotation)
        val bytes = turned(original, turns)
        val cut = cutsOut(chosenArea, settings.onlyPage, onDevice = local != null)
        val raster = if (cut) withContext(Dispatchers.Default) { ImagePreparer.decode(bytes) } else null
        val area = raster
            ?.let { pixels -> areaToSend(chosenArea, settings.onlyPage) { withContext(Dispatchers.Default) { PageFinder.find(pixels) } } }
        val stamp = ScanStamp(scanSpec(settings, device = local != null, area), turns, original.size.toLong(), contentHash(original))
        if (!fresh) {
            history.reuse(item, settings.targetLanguage, stamp)?.let { stored ->
                // A history entry opens as it was stored, whatever would be sent today.
                return Scanned(stored, offline = local != null, area = area.takeIf { item.historyId == null }).also { put(key, it) }
            }
        }
        // Tall pages (screenshots, webtoon strips) go up in full-resolution bands. Search
        // makes its own untranslated upload (searchSession), so this needs no session.
        val scanned = when {
            local != null -> Scanned(local.scan(bytes, settings, download = true), offline = true)
            else -> try {
                val result = scanSwapping(settings) {
                    val options = it.toScanOptions()
                    if (raster == null) lens.scanTiled(bytes, options) else lens.scanTiled(raster, options, area ?: Region.Whole)
                }
                Scanned(result, area = area)
            } catch (e: Exception) {
                fallback(bytes, settings, e).let { if (area == null) it else it.copy(result = it.result.inside(area), area = area) }
            }
        }
        // A fallback is not remembered: the next look at the page should try Lens again.
        val chosen = !scanned.offline || local != null
        if (chosen) {
            put(key, scanned)
            // History is a convenience: saving it must neither hold the page up nor fail the scan.
            scope.launch {
                runCatching { history.record(item, bytes, settings, scanned.result, turns, stamp, place) }
                    .onFailure { log.w(it) { "history not saved" } }
            }
        }
        return scanned
    }

    /**
     * The on-device scan that stands in for a Lens request that failed with
     * [error], or [error] again when there is no stand-in: the build has none,
     * the user turned it off, the image itself is unreadable, or it failed too
     * (its error then rides along as suppressed, for the message).
     */
    private suspend fun fallback(image: ByteArray, settings: AppSettings, error: Exception): Scanned {
        val local = onDevice
        if (local == null || !settings.onDevice.fallback || error is CancellationException || error is LensException.UnreadableImage) throw error
        log.w(error) { "Lens failed; scanning on the device" }
        return try {
            // No downloads: the usual reason to be here is that there is no network.
            Scanned(local.scan(image, settings, download = false), offline = true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error.addSuppressed(e)
            throw error
        }
    }

    /**
     * Runs [scan] with [settings], and once more into the second language when
     * the text turned out to be in the target language already (see swapTarget).
     */
    private suspend fun scanSwapping(settings: AppSettings, scan: suspend (AppSettings) -> ScanResult): ScanResult {
        val first = scan(settings)
        val other = settings.swapTarget(first.language) ?: return first
        log.d { "the text is in ${first.language} already; translating into $other" }
        return scan(settings.copy(targetLanguage = other))
    }

    /**
     * Scans one prepared frame for the screen translator: Lens, with the same
     * on-device stand-in as [scan], and nothing remembered.
     */
    suspend fun scanFrame(frame: PreparedImage, settings: AppSettings): ScanResult {
        onDevice?.takeIf { settings.onDevice.always }?.let { return it.scan(frame.jpeg, settings, download = true) }
        return try {
            scanSwapping(settings) { lens.scan(frame, it.toScanOptions()) }
        } catch (e: Exception) {
            fallback(frame.jpeg, settings, e).result
        }
    }

    /**
     * The search session holding [item]'s upload, for visual search. A page
     * scanned earlier in this run already has one; a page from history or an
     * expired one is uploaded again first.
     */
    override suspend fun searchSession(item: GalleryItem, settings: AppSettings, rotation: Int): SearchTarget {
        // Lens lists the objects in a picture only for a plain request: with the
        // TRANSLATE filter overlay_objects comes back empty. Search therefore has
        // its own session and upload, without translation.
        val key = cacheKey(item, settings, rotation) + "|search"
        lock.withLock { searchTargets[key] }?.let { return it }
        return searchFlights.run(key) { uploadForSearch(key, item, settings, rotation) }
    }

    private suspend fun uploadForSearch(key: String, item: GalleryItem, settings: AppSettings, rotation: Int): SearchTarget {
        lock.withLock { searchTargets[key] }?.let { return it }
        val session = lens.searchSession(PAGE)
        val options = settings.toScanOptions().copy(targetLanguage = null, sourceLanguage = null)
        // Turned like the shown page, so regions drawn on it and object boxes line up.
        val target = SearchTarget(session, session.scan(uploadBytes(item, rotation), options).objects)
        lock.withLock {
            searchTargets[key] = target
            if (searchTargets.size > SESSIONS) searchTargets.remove(searchTargets.keys.first())
        }
        return target
    }

    /** A text-only Google search: no upload. */
    override fun searchTextUrl(text: String): String = lens.searchSession(PAGE).searchTextUrl(text)

    /** Seeds the cache with a result already known, e.g. from history, so opening it costs no request. */
    suspend fun prime(item: GalleryItem, settings: AppSettings, result: ScanResult) = put(cacheKey(item, settings), Scanned(result))

    private suspend fun put(key: String, scanned: Scanned) = lock.withLock {
        cache.remove(key)?.let { cachedBytes -= it.result.weight() }
        cache[key] = scanned
        cachedBytes += scanned.result.weight()
        // A page's erase patches can be raw RGBA, megabytes each: bound the bytes, not just the count.
        while (cache.size > 1 && (cache.size > CACHE_SIZE || cachedBytes > CACHE_BYTES)) {
            val oldest = cache.keys.first()
            cache.remove(oldest)?.let { cachedBytes -= it.result.weight() }
        }
    }

    /** Drops the in-memory results (not the ones being fetched): the app is out of sight. */
    fun trim() {
        // Called from the main thread by the system; never wait on a scan for it.
        if (!lock.tryLock()) return
        try {
            cache.clear()
            cachedBytes = 0
            searchTargets.clear()
        } finally {
            lock.unlock()
        }
    }

    /** Roughly what [this] holds in memory: its patches, plus a little for text and boxes. */
    private fun ScanResult.weight(): Long {
        var bytes = 4_096L
        for (p in paragraphs) for (line in p.lines) {
            val patch = line.translationStyle?.background ?: continue
            bytes += patch.image.size + (patch.textMask?.size ?: 0)
        }
        return bytes
    }

    /** The rotation is part of the key: the 0° and 90° scans of a page have different boxes. */
    private fun cacheKey(item: GalleryItem, s: AppSettings, rotation: Int = 0) =
        "${item.key}|${s.targetLanguage}|${s.sourceLanguage}|${s.ocrLanguage}|${s.swapSpec()}|r${quarterTurns(rotation)}" +
            if (s.onlyPage || item.key in areas) "|" + (areas[item.key]?.spec() ?: "page") else ""

    private companion object {
        const val CACHE_SIZE = 200
        /** History keeps every result on disk; this is only the quick path for paging back. */
        const val CACHE_BYTES = 32L * 1024 * 1024
        const val SESSIONS = 12
        /** The results page in the app's language. */
        val PAGE = SearchPageOptions(uiLanguage = "ru")
    }
}

/** This part of a picture after the picture is turned [turns] quarter turns clockwise. */
internal fun Region.turned(turns: Int): Region =
    (0 until quarterTurns(turns)).fold(this) { r, _ -> Region(1f - r.bottom, r.left, r.height, r.width) }

private fun Region.spec(): String = listOf(left, top, width, height).joinToString(",") { (it * 10_000).roundToInt().toString() }

/** Only the paragraphs in [area]: what a scan of that part alone would have found. */
private fun ScanResult.inside(area: Region): ScanResult = copy(
    paragraphs = paragraphs.filter { p ->
        p.box?.let { it.centerX in area.left..area.right && it.centerY in area.top..area.bottom } ?: true
    },
)

/**
 * How a scan was asked for, as history stores it: the source language, the
 * recognition hint, the scanner and the part of the picture ([area]; null for all of it).
 */
internal fun scanSpec(settings: AppSettings, device: Boolean, area: Region? = null): String =
    "${settings.sourceLanguage ?: "auto"}|${settings.ocrLanguage}|${if (device) "device" else "lens"}" +
        // A result that may have gone into the second language is that language's, not the target's.
        settings.swapSpec().let { if (it == "-") "" else "|2:$it" } +
        (area?.let { "|a:" + it.spec() } ?: "")

/** What the second-language swap would do with these settings: its language, or "-" when it cannot happen. */
fun AppSettings.swapSpec(): String =
    secondLanguage?.takeIf { sourceLanguage == null && !sameLanguage(it, targetLanguage) } ?: "-"

/** A page uploaded for search: the session to search through and the objects Lens found on it. */
/**
 * Whether only a part of a picture might be sent: a scan on the device sends nothing, so there
 * is nothing to leave out; otherwise when a part was chosen by hand, or the page is looked for.
 */
internal fun cutsOut(chosen: Region?, onlyPage: Boolean, onDevice: Boolean): Boolean = !onDevice && (chosen != null || onlyPage)

/**
 * The part of a picture to send, null for all of it: what was chosen by hand, whatever the
 * setting; else, with [onlyPage] on, the page [find] finds.
 */
internal suspend fun areaToSend(chosen: Region?, onlyPage: Boolean, find: suspend () -> Region?): Region? =
    (chosen ?: if (onlyPage) find() else null)?.takeIf { it != Region.Whole }

class SearchTarget(val session: LensSearchSession, val objects: List<DetectedObject>)

fun AppSettings.toScanOptions() = ScanOptions(
    ocrLanguage = ocrLanguage,
    targetLanguage = targetLanguage,
    sourceLanguage = sourceLanguage,
)
