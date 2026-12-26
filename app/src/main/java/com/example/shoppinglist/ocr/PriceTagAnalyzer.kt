package com.example.shoppinglist.ocr

import android.util.Log
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Rulează OCR pe fiecare cadru și transmite prețul ales de [PriceTagSelector]
 * împreună cu denumirea sugerată de [TitleExtractor].
 * Apelat pe executorul de analiză al CameraX.
 */
class PriceTagAnalyzer(
    private val activeStore: () -> StoreHint?,
    private val onResult: (ScanResult) -> Unit,
) : ImageAnalysis.Analyzer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    @ExperimentalGetImage
    override fun analyze(imageProxy: ImageProxy) {
        val store = activeStore()
        if (store == null || imageProxy.image == null) {
            imageProxy.close()
            return
        }
        try {
            val input = InputImage.fromMediaImage(requireNotNull(imageProxy.image), imageProxy.imageInfo.rotationDegrees)
            val grid = if (store == StoreHint.PENNY) {
                try {
                    RednessGrid.from(imageProxy)
                } catch (e: Exception) {
                    Log.w(TAG, "Analiză fără culoare", e)
                    null
                }
            } else null
            recognizer.process(input).addOnCompleteListener { task ->
                try {
                    if (task.isSuccessful && activeStore() == store) {
                        val lines = task.result.toOcrLines()
                        val selection = PriceTagSelector.select(lines, store) { grid?.redFraction(it) ?: 0f }
                        val title = selection?.let { TitleExtractor.extract(lines, it.line) }
                        onResult(ScanResult(price = selection?.candidate, title = title))
                    } else if (!task.isSuccessful) {
                        Log.w(TAG, "Eroare OCR", task.exception)
                    }
                } finally {
                    imageProxy.close()
                }
            }
        } catch (e: Exception) {
            imageProxy.close()
            Log.e(TAG, "OCR nu a putut porni", e)
        }
    }

    fun close() {
        recognizer.close()
    }

    private fun Text.toOcrLines(): List<OcrLine> =
        textBlocks.flatMap { block ->
            block.lines.map { line ->
                val rect = line.boundingBox
                OcrLine(
                    text = line.text,
                    heightPx = (rect?.height() ?: 1).toFloat(),
                    box = rect?.let { PixelBox(it.left, it.top, it.right, it.bottom) },
                )
            }
        }

    private companion object {
        const val TAG = "PriceTagAnalyzer"
    }
}
