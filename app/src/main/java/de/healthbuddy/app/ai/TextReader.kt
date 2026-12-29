package de.healthbuddy.app.ai

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import de.healthbuddy.app.food.TextRow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Texterkennung auf dem Handy (ML Kit, in der App enthalten): kostenlos, ohne Netz und ohne Schlüssel. */
object TextReader {
    suspend fun read(bmp: Bitmap): List<TextRow> {
        val reader = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        return try {
            suspendCancellableCoroutine { c ->
                reader.process(InputImage.fromBitmap(bmp, 0))
                    .addOnSuccessListener { t ->
                        c.resume(t.textBlocks.flatMap { it.lines }.mapNotNull { l -> l.boundingBox?.let { b -> TextRow(l.text, b.left, b.top, b.right, b.bottom) } })
                    }
                    .addOnFailureListener { if (c.isActive) c.resumeWithException(it) }
            }
        } finally {
            reader.close()
        }
    }
}
