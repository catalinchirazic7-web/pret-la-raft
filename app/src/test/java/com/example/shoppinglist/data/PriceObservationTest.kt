package com.example.shoppinglist.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PriceObservationTest {

    @Test
    fun titleKeyIgnoresCaseDiacriticsAndPunctuation() {
        assertEquals(priceTitleKey("Unt de masă 200g"), priceTitleKey("UNT DE MASA, 200g"))
        assertEquals("lapte zi", priceTitleKey("Lapte-Zi!"))
    }
}
