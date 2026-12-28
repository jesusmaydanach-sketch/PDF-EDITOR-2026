package com.example.engine

import android.graphics.Bitmap
import com.example.model.Block
import com.example.model.BlockKind
import com.example.model.LayoutEngine
import com.example.model.Sheet
import com.example.model.newUid
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.max

object OcrEngine {
    /** Runs offline on-device ML Kit Latin OCR (Spanish + English) on a rendered page bitmap. */
    suspend fun recognize(bitmap: Bitmap, page: Sheet): List<Block> {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val input = InputImage.fromBitmap(bitmap, 0)
        val result = suspendCancellableCoroutine { cont ->
            recognizer.process(input)
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }
        val sx = page.w / bitmap.width.toFloat()
        val sy = page.h / bitmap.height.toFloat()
        val blocks = mutableListOf<Block>()
        for (textBlock in result.textBlocks) {
            for (line in textBlock.lines) {
                val rect = line.boundingBox ?: continue
                val clean = line.text.trim()
                if (clean.isEmpty()) continue
                val x = (rect.left * sx).coerceIn(0f, page.w)
                val y = (rect.top * sy).coerceIn(0f, page.h)
                val w = max(12f, rect.width() * sx).coerceAtMost(page.w - x)
                val h = max(8f, rect.height() * sy)
                val size = (h * 0.85f).coerceIn(6f, 72f)
                blocks.add(
                    Block(
                        id = newUid(),
                        kind = BlockKind.TEXT,
                        x = x,
                        y = y,
                        w = w,
                        h = h,
                        font = "Arial",
                        size = LayoutEngine.round2(size),
                        lineHeight = 1.2f,
                        color = "#1C242C",
                        text = clean,
                        lines = listOf(clean),
                        ocr = true,
                        native = true,
                        changed = false
                    )
                )
            }
        }
        recognizer.close()
        return blocks
    }
}
