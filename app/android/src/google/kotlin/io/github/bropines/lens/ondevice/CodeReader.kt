package io.github.bropines.lens.ondevice

import android.graphics.Point
import androidx.compose.ui.geometry.Offset
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import io.github.bropines.lens.app.ui.camera.CodeHit
import io.github.bropines.lens.app.ui.camera.ScannedCode
import io.github.bropines.lens.app.ui.camera.decodeUpright
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * The google flavor's last try at a code in a picture, when the open decoders found none: ML Kit's
 * scanner. It reads on the device, but comes with Google Play services, which download it when it
 * is first asked for; until then, and without Play services, it finds nothing.
 */
suspend fun readCodeWithGoogle(image: ByteArray): CodeHit? = withContext(Dispatchers.Default) {
    val bitmap = decodeUpright(image, SIDE) ?: return@withContext null
    try {
        val codes = BarcodeScanning.getClient().use { scanner ->
            // To the end even if cancelled: the scanner is still reading the bitmap, which is recycled below.
            withContext(NonCancellable) { scanner.process(InputImage.fromBitmap(bitmap, 0)).await() }
        }
        // What was found, never what it says.
        android.util.Log.d("Codes", "ML Kit: ${codes.size} code(s) in ${bitmap.width}x${bitmap.height}")
        val code = codes.firstOrNull { !it.rawValue.isNullOrBlank() } ?: return@withContext null
        val corners = code.cornerPoints.orEmpty().map { p: Point -> Offset(p.x.toFloat() / bitmap.width, p.y.toFloat() / bitmap.height) }
        CodeHit(ScannedCode(code.rawValue!!, formatName(code.format)), corners)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("Codes", "ML Kit could not look for codes: ${e.message}")
        null
    } finally {
        bitmap.recycle()
    }
}

/** ZXing's name for the format, as the rest of the app knows it. */
private fun formatName(format: Int): String = when (format) {
    Barcode.FORMAT_QR_CODE -> "QR_CODE"
    Barcode.FORMAT_DATA_MATRIX -> "DATA_MATRIX"
    Barcode.FORMAT_AZTEC -> "AZTEC"
    Barcode.FORMAT_PDF417 -> "PDF_417"
    Barcode.FORMAT_EAN_13 -> "EAN_13"
    Barcode.FORMAT_EAN_8 -> "EAN_8"
    Barcode.FORMAT_UPC_A -> "UPC_A"
    Barcode.FORMAT_UPC_E -> "UPC_E"
    Barcode.FORMAT_CODE_128 -> "CODE_128"
    Barcode.FORMAT_CODE_39 -> "CODE_39"
    Barcode.FORMAT_ITF -> "ITF"
    else -> "OTHER"
}

private const val SIDE = 2048

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { continuation ->
    addOnSuccessListener { continuation.resume(it) }
    addOnFailureListener { continuation.resumeWithException(it) }
    addOnCanceledListener { continuation.cancel() }
}
