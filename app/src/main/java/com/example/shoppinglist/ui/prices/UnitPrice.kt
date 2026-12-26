package com.example.shoppinglist.ui.prices

enum class Measure(val label: String, val base: String, val factor: Double) {
    GRAM("g", "kg", 0.001), KG("kg", "kg", 1.0),
    ML("ml", "l", 0.001), L("l", "l", 1.0),
}

data class Pack(val amount: Double, val measure: Measure) {
    fun rate(price: Double) = price / (amount * measure.factor)
}

private val sizePattern = Regex(
    """(?i)(?<![\d.,])(?:(\d+)\s*[x×]\s*)?(\d+(?:[.,]\d+)?)\s*(kg|gr?|ml|cl|l)(?!\p{L})"""
)

fun inputPack(text: String): Pack? = if (sizePattern.matches(text.trim())) packFrom(text) else null

fun packFrom(title: String): Pack? {
    val hit = sizePattern.findAll(title).singleOrNull() ?: return null
    val (count, value, unit) = hit.destructured
    val amount = value.replace(',', '.').toDouble() * (count.toDoubleOrNull() ?: 1.0)
    if (!amount.isFinite() || amount <= 0) return null
    return when (unit.lowercase()) {
        "kg" -> Pack(amount, Measure.KG)
        "g", "gr" -> Pack(amount, Measure.GRAM)
        "l" -> Pack(amount, Measure.L)
        "cl" -> Pack(amount * 10, Measure.ML)
        else -> Pack(amount, Measure.ML)
    }
}

fun compareRates(a: Pack, priceA: Double, b: Pack, priceB: Double): Double? =
    if (a.measure.base != b.measure.base) null else a.rate(priceA) - b.rate(priceB)
