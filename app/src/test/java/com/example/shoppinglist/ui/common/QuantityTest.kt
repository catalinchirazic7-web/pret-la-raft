package com.example.shoppinglist.ui.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuantityTest {

    @Test
    fun parsesWholeNumbers() {
        assertEquals(1, parseQuantity("1"))
        assertEquals(6, parseQuantity("6"))
        assertEquals(24, parseQuantity(" 24 "))
    }

    @Test
    fun acceptsUpperBound() {
        assertEquals(999, parseQuantity("999"))
    }

    @Test
    fun rejectsZeroNegativeAndDecimals() {
        assertNull(parseQuantity("0"))
        assertNull(parseQuantity("-3"))
        assertNull(parseQuantity("2.5"))
        assertNull(parseQuantity("2,5"))
    }

    @Test
    fun rejectsBlankOrTooLarge() {
        assertNull(parseQuantity(""))
        assertNull(parseQuantity("   "))
        assertNull(parseQuantity("1000"))
        assertNull(parseQuantity("abc"))
    }

    @Test
    fun presetsIncludeCommonCaseSizes() {
        assertEquals(listOf(1, 6, 12, 24), QUANTITY_PRESETS)
    }
}
