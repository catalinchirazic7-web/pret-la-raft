package com.example.shoppinglist.ui.shoppinglist

import com.example.shoppinglist.data.ShoppingItem
import com.example.shoppinglist.data.TargetStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingSectionsTest {

    private val items = listOf(
        ShoppingItem(id = 1, title = "Apă", targetStore = TargetStore.LIDL, estimatedPrice = 1.50, quantity = 6),
        ShoppingItem(id = 2, title = "Iaurt", targetStore = TargetStore.PENNY, estimatedPrice = 5.29),
        ShoppingItem(id = 3, title = "Lapte", targetStore = TargetStore.LIDL, estimatedPrice = 6.49),
    )

    @Test
    fun groupsByStoreKeepingListOrder() {
        val sections = items.bySection()
        assertEquals(listOf(TargetStore.LIDL, TargetStore.PENNY), sections.map { it.store })
        assertEquals(listOf(1L, 3L), sections[0].items.map { it.id })
    }

    @Test
    fun sectionTotalsUseLineTotals() {
        val sections = items.bySection()
        assertEquals(9.00 + 6.49, sections[0].total, 0.001)
        assertEquals(5.29, sections[1].total, 0.001)
    }

    @Test
    fun emptyListHasNoSections() {
        assertTrue(emptyList<ShoppingItem>().bySection().isEmpty())
    }

    @Test
    fun overBudgetOnlyWhenBudgetIsSetAndExceeded() {
        assertFalse(isOverBudget(total = 100.0, budget = null))
        assertFalse(isOverBudget(total = 100.0, budget = 100.0))
        assertTrue(isOverBudget(total = 100.01, budget = 100.0))
    }
}
