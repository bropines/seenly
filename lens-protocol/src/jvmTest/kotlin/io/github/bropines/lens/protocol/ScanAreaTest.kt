package io.github.bropines.lens.protocol

import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.shouldBe
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import lens.LensOverlayObjectsResponse
import lens.LensOverlayServerRequest
import lens.LensOverlayServerResponse
import kotlin.test.Test

class ScanAreaTest {
    @Test
    fun onlyTheAreaIsSent() = runTest {
        val red = 0xFFFF0000.toInt()
        val blue = 0xFF0000FF.toInt()
        // Blue from 200 to 599, red above and below it.
        val raster = Raster(400, 800, IntArray(400 * 800) { if (it / 400 in 200..599) blue else red })
        var sent: Raster? = null
        val engine = MockEngine { request ->
            val image = LensOverlayServerRequest.ADAPTER.decode(request.body.toByteArray()).objects_request!!.image_data!!
            sent = ImagePreparer.decode(image.payload!!.image_bytes!!.toByteArray())
            respond(LensOverlayServerResponse(objects_response = LensOverlayObjectsResponse()).encode(), HttpStatusCode.OK)
        }
        val result = LensClient(HttpClient(engine)).scanTiled(raster, area = Region(0.25f, 0.25f, 0.5f, 0.5f))

        sent!!.width shouldBe 200
        sent!!.height shouldBe 400
        // Not a red pixel among them, give or take JPEG.
        sent!!.argb.none { (it shr 16 and 0xFF) > 60 } shouldBe true
        result.imageWidth shouldBe 400
        result.imageHeight shouldBe 800
    }

    @Test
    fun boxesAreMovedToTheWholeImage() {
        val box = Box(0.5f, 0.25f, 0.5f, 0.1f, 0.3f)
        val line = Line("a", listOf(Word("a", null, box)), box, null, null)
        val result = ScanResult(
            listOf(Paragraph("a", listOf(line), box, null, WritingDirection.LeftToRight, null)),
            "ja", 200, 400, listOf(DetectedObject("1", box)),
        ).placedIn(PixelRect(100, 200, 200, 400), 400, 800)

        val paragraph = result.paragraphs.single()
        val boxes = listOf(paragraph.box!!, paragraph.lines[0].box!!, paragraph.lines[0].words[0].box!!, result.objects[0].box)
        for (placed in boxes) {
            placed.centerX shouldBe (0.5f plusOrMinus 1e-5f)
            placed.centerY shouldBe (0.375f plusOrMinus 1e-5f)
            placed.width shouldBe (0.25f plusOrMinus 1e-5f)
            placed.height shouldBe (0.05f plusOrMinus 1e-5f)
            placed.rotation shouldBe 0.3f
        }
    }
}
