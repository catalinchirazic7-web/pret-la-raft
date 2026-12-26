package com.example.shoppinglist.ocr

/** Rezultatul unui cadru OCR: prețul ales și denumirea sugerată de pe etichetă (ambele pot lipsi). */
data class ScanResult(
    val price: PriceCandidate?,
    val title: String?,
)

/** Coordonatele vizorului în PreviewView, cu scalare FILL_CENTER. */
data class ScanFrame(val width: Int, val height: Int, val panel: Int) {
    val top = maxOf(height * 0.13f, (height - panel - height * 0.28f) / 2f)
    val bottom = minOf(top + height * 0.28f, (height - panel).toFloat())

    fun contains(box: PixelBox?, imageWidth: Int, imageHeight: Int): Boolean {
        if (box == null || width <= 0 || height <= 0) return false
        val scale = maxOf(width.toFloat() / imageWidth, height.toFloat() / imageHeight)
        val x = width / 2f + (box.left + box.right - imageWidth) * scale / 2f
        val y = height / 2f + (box.top + box.bottom - imageHeight) * scale / 2f
        return x in width * 0.1f..width * 0.9f && y in top..bottom
    }
}

class ScanRequest(val store: StoreHint, val frame: ScanFrame)
