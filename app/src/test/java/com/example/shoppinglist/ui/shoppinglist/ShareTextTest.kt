package com.example.shoppinglist.ui.shoppinglist

import com.example.shoppinglist.data.ShoppingItem
import com.example.shoppinglist.data.TargetStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareTextTest {

    @Test
    fun emptyListHasFixedMessage() {
        assertEquals("Lista de cumpărături este goală.", buildShareText(emptyList()))
    }

    @Test
    fun listsStoresItemsQuantitiesAndTotal() {
        val text = buildShareText(
            listOf(
                ShoppingItem(id = 1, title = "Apă", targetStore = TargetStore.LIDL, estimatedPrice = 1.50, quantity = 6),
                ShoppingItem(
                    id = 2,
                    title = "Iaurt",
                    targetStore = TargetStore.PENNY,
                    estimatedPrice = 5.29,
                    isBought = true,
                ),
            ),
        )
        assertTrue(text.startsWith("Lista de cumpărături"))
        assertTrue(text.contains("Lidl (9,00 lei)"))
        assertTrue(text.contains("- Apă ×6 · 9,00 lei"))
        assertTrue(text.contains("✓ Iaurt · 5,29 lei"))
        assertTrue(text.endsWith("Total estimat: 14,29 lei"))
    }
}
