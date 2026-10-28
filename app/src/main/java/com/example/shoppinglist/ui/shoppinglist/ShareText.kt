package com.example.shoppinglist.ui.shoppinglist

import com.example.shoppinglist.data.ShoppingItem
import com.example.shoppinglist.data.lineTotal
import com.example.shoppinglist.ui.common.formatLei

/**
 * Textul listei pentru partajare (WhatsApp, SMS etc.): pe magazine, cu cantitățile și totalul.
 * Articolele bifate au un marcaj „✓”.
 */
fun buildShareText(items: List<ShoppingItem>): String {
    val sections = items.bySection()
    if (sections.isEmpty()) return "Lista de cumpărături este goală."

    return buildString {
        appendLine("Lista de cumpărături")
        sections.forEach { section ->
            appendLine()
            appendLine("${section.store.displayName} (${section.total.formatLei()})")
            section.items.forEach { item ->
                val check = if (item.isBought) "✓ " else "- "
                val quantity = if (item.quantity > 1) " ×${item.quantity}" else ""
                appendLine("$check${item.title}$quantity · ${item.lineTotal.formatLei()}")
            }
        }
        appendLine()
        append("Total estimat: ${items.sumOf { it.lineTotal }.formatLei()}")
    }
}
