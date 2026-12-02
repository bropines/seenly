package io.github.bropines.lens.app.ui.viewer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import io.github.bropines.lens.app.data.GalleryItem
import io.github.bropines.lens.app.data.history.ScanStamp
import io.github.bropines.lens.app.data.history.contentHash
import io.github.bropines.lens.app.data.scanSpec
import io.github.bropines.lens.app.readme.Demo
import io.github.bropines.lens.app.ui.LANDSCAPE
import io.github.bropines.lens.app.ui.ScreenTest
import io.github.bropines.lens.protocol.Box
import io.github.bropines.lens.protocol.ImagePreparer
import io.github.bropines.lens.protocol.PageFinder
import io.github.bropines.lens.protocol.Region
import io.github.bropines.lens.protocol.ScanResult
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import java.io.File

/** A reader's screenshot with the demo page in it, opened with only the page to be sent. */
class AreaScreenTest : ScreenTest() {
    private val where = Rect(0, 420, 1080, 420 + 1080 * 3 / 2)

    /** The demo page on [background], under a status bar and above a page number, as a JPEG. */
    private fun screenshot(background: Int = Color.BLACK, ink: Int = Color.WHITE): File {
        val page = BitmapFactory.decodeFile(Demo.image("manga.png").path)
        where.bottom = where.top + where.width() * page.height / page.width
        val bitmap = Bitmap.createBitmap(1080, 2400, Bitmap.Config.ARGB_8888)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            color = ink
            textSize = 40f
        }
        Canvas(bitmap).apply {
            drawColor(background)
            drawText("12:30", 60f, 80f, paint)
            drawText("87%", 940f, 80f, paint)
            drawText("5 / 24", 490f, 2340f, paint)
            drawBitmap(page, null, where, paint)
        }
        val file = File(File(graph.services.dataDir, "pictures").apply { mkdirs() }, "reader.jpg")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return file
    }

    /** The demo scan, with the page where the screenshot has it. */
    private fun scan(): ScanResult {
        fun Box.placed() = Box(
            (where.left + centerX * where.width()) / 1080, (where.top + centerY * where.height()) / 2400,
            width * where.width() / 1080, height * where.height() / 2400, rotation,
        )
        return Demo.scan("manga.png", "en").let { scan ->
            scan.copy(
                imageWidth = 1080,
                imageHeight = 2400,
                paragraphs = scan.paragraphs.map { p ->
                    p.copy(
                        box = p.box?.placed(),
                        lines = p.lines.map { l -> l.copy(box = l.box?.placed(), words = l.words.map { it.copy(box = it.box?.placed()) }) },
                    )
                },
            )
        }
    }

    private fun open(): ViewerViewModel {
        val file = screenshot()
        val bytes = file.readBytes()
        val area = PageFinder.find(ImagePreparer.decode(bytes))
        assertNotNull("the demo page was not found", area)
        val sent = area!!.toPixels(1080, 2400)
        assertTrue("$sent cuts $where", sent.y <= where.top && sent.y + sent.height >= where.bottom && sent.width == 1080)
        assertTrue("$sent takes in the bars", sent.y > 90 && sent.y + sent.height < 2300)

        val item = GalleryItem(PlatformFile(file.path))
        val only = settings.copy(onlyPage = true)
        // Read in an earlier session with this very part sent: the viewer finds it again, and its scan.
        runBlocking {
            graph.settings.update { only }
            val stamp = ScanStamp(scanSpec(only, device = false, area), 0, bytes.size.toLong(), contentHash(bytes))
            graph.history.record(item, bytes, only, scan(), 0, stamp, null)
        }
        graph.gallery.openItems(listOf(item), "reader.jpg")
        val vm = ViewerViewModel(graph.gallery.current.value!!, graph.scans, graph.settings, graph.gallery)
        show { ViewerScreen(vm, graph.services, graph.translator, onBack = {}, onTranslateText = {}) }
        settle()
        assertEquals(area, (vm.pages.value[0] as PageState.Ready).area)
        return vm
    }

    @Test
    fun theFoundPageIsFramedAndCanBeChanged() {
        val vm = open()
        snap("area-found")

        compose.onNodeWithContentDescription("Part to translate").performClick()
        settle(5)
        compose.onNodeWithText("Cancel").assertIsDisplayed()
        compose.onNodeWithText("Find the page").assertDoesNotExist()

        compose.onNodeWithText("Whole image").performClick()
        settle(5)
        assertEquals(Region.Whole, vm.chosenArea(0))

        compose.onNodeWithContentDescription("Part to translate").performClick()
        settle(5)
        compose.onNodeWithText("Find the page").performClick()
        settle(5)
        assertEquals(null, vm.chosenArea(0))
        assertNotNull((vm.pages.value[0] as PageState.Ready).area)
    }

    @Test
    @Config(sdk = [35], qualifiers = LANDSCAPE)
    fun onItsSideToo() {
        open()
        snap("area-land-found")
        compose.onNodeWithContentDescription("Part to translate").performClick()
        settle(5)
        compose.onNodeWithText("Cancel").assertIsDisplayed()
    }

    // Outside its dialog: a picture of a full-screen dialog shows the window beneath it.
    private fun editor(name: String) {
        val file = screenshot()
        val found = PageFinder.find(ImagePreparer.decode(file.readBytes()))!!
        var chosen: Region? = null
        val image = BitmapFactory.decodeFile(file.path).asImageBitmap()
        show { AreaEditorContent(image, found, byHand = true, onDismiss = {}, onChoose = { chosen = it }) }
        settle(5)
        snap(name)
        // From the middle of the picture, where the whole frame is held, 200 pixels up.
        compose.onNodeWithContentDescription("Part to translate").performTouchInput {
            swipe(center, center - Offset(0f, 200f), durationMillis = 300)
        }
        compose.onNodeWithText("Translate").performClick()
        compose.waitForIdle()
        assertTrue("${chosen?.top} is not above ${found.top}", chosen!!.top < found.top)
        assertEquals(found.height, chosen!!.height, 1e-4f)
    }

    @Test
    fun theFrameIsMovedByHand() {
        editor("area-editor")
    }

    @Test
    @Config(sdk = [35], qualifiers = LANDSCAPE)
    fun theFrameIsMovedByHandOnItsSide() {
        editor("area-land-editor")
    }

    @Test
    fun aWhitePageInAWhiteReaderIsNotCutToItsPanels() {
        val bytes = screenshot(background = Color.WHITE, ink = Color.BLACK).readBytes()
        assertEquals(null, PageFinder.find(ImagePreparer.decode(bytes)))
    }

    @Test
    fun withTheSettingOffAPartCanStillBeChosenByHand() {
        val item = page("menu.jpg", "menu.jpg")
        graph.gallery.openItems(listOf(item), "menu.jpg")
        val vm = ViewerViewModel(graph.gallery.current.value!!, graph.scans, graph.settings, graph.gallery)
        show { ViewerScreen(vm, graph.services, graph.translator, onBack = {}, onTranslateText = {}) }
        settle()
        compose.onNodeWithContentDescription("Part to translate").performClick()
        settle(5)
        compose.onNodeWithText("Translate").assertIsDisplayed()
        // Nothing is looked for with the setting off: there is no page to go back to finding.
        compose.onNodeWithText("Find the page").assertDoesNotExist()
    }
}
