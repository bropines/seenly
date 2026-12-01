package io.github.bropines.lens.app.ui.camera

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream

/** Codes other than QR ones in pictures. WeChat's native decoder cannot load here, so ZXing reads them all. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class ReadCodeTest {
    @Test
    fun readsABarcode() = reads("4006381333931", BarcodeFormat.EAN_13, 600, 240)

    @Test
    fun readsAProductCode128() = reads("SEENLY-128", BarcodeFormat.CODE_128, 700, 240)

    // ZXing looks for these two outwards from the middle of the picture, so that is where they must be.
    @Test
    fun readsDataMatrixInTheMiddle() = reads("data matrix", BarcodeFormat.DATA_MATRIX, 300, 300, left = 450f, top = 300f)

    @Test
    fun readsAztecInTheMiddle() = reads("aztec", BarcodeFormat.AZTEC, 300, 300, left = 450f, top = 300f)

    @Test
    fun readsQrWithoutTheNativeDecoder() = reads("https://example.com/qr", BarcodeFormat.QR_CODE, 400, 400)

    @Test
    fun findsNothingInAPlainPicture() {
        val plain = Bitmap.createBitmap(900, 600, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.LTGRAY) }
        assertNull(runBlocking { readCode(png(plain)) })
    }

    @Test
    fun findsNothingInSomethingThatIsNoPicture() {
        assertNull(runBlocking { readCode("not a picture".toByteArray()) })
    }

    private fun reads(text: String, format: BarcodeFormat, width: Int, height: Int, left: Float = 250f, top: Float = 200f) {
        val hit = runBlocking { readCode(png(picture(text, format, width, height, left, top))) }
        assertNotNull("no code found", hit)
        assertEquals(text, hit!!.code.text)
        assertEquals(format.name, hit.code.format)
        // The frame is drawn from these: at least two, all on the code's part of the picture.
        assertTrue("points: ${hit.corners}", hit.corners.size >= 2)
        hit.corners.forEach {
            assertTrue("$it", it.x in left / WIDTH - 0.02f..(left + width) / WIDTH + 0.02f)
            assertTrue("$it", it.y in top / HEIGHT - 0.02f..(top + height) / HEIGHT + 0.02f)
        }
    }

    private fun picture(text: String, format: BarcodeFormat, width: Int, height: Int, left: Float, top: Float): Bitmap {
        val matrix = MultiFormatWriter().encode(text, format, width, height)
        val code = Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888)
        for (y in 0 until matrix.height) for (x in 0 until matrix.width) {
            code.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
        }
        return Bitmap.createBitmap(WIDTH.toInt(), HEIGHT.toInt(), Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
            // Some writers return the code at one pixel per module, whatever size was asked for.
            Canvas(this).drawBitmap(Bitmap.createScaledBitmap(code, width, height, false), left, top, null)
        }
    }

    private fun png(bitmap: Bitmap): ByteArray =
        ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    private companion object {
        const val WIDTH = 1200f
        const val HEIGHT = 900f
    }
}
