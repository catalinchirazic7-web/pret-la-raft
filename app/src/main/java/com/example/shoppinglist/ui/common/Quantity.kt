package com.example.shoppinglist.ui.common

private val QUANTITY_PATTERN = Regex("""\d{1,3}""")

const val MIN_QUANTITY = 1
const val MAX_QUANTITY = 999

/** Cantitățile rapide oferite în cardul de confirmare (ex. un bax de 6 sau 12 bucăți). */
val QUANTITY_PRESETS = listOf(1, 6, 12, 24)

/**
 * Transformă textul introdus într-o cantitate întreagă (ex. "6", " 12 ").
 * Întoarce null dacă textul nu este un număr între 1 și 999.
 */
fun parseQuantity(raw: String): Int? {
    val trimmed = raw.trim()
    if (!QUANTITY_PATTERN.matches(trimmed)) return null
    return trimmed.toInt().takeIf { it in MIN_QUANTITY..MAX_QUANTITY }
}
