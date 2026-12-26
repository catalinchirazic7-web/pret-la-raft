package com.example.shoppinglist.data

import com.example.shoppinglist.ocr.OcrLine
import com.example.shoppinglist.ocr.PixelBox
import com.example.shoppinglist.ocr.PriceTagSelector
import com.example.shoppinglist.ocr.StoreHint
import org.junit.Assert.assertEquals
import org.junit.Test

class WeeklyCatalogTest {
    private val lidl = CatalogProduct(0, CatalogStore.LIDL, "Lapte", 5.0, "Lactate", 10)
    private val penny = lidl.copy(storeName = CatalogStore.PENNY)

    @Test fun staleRemoteCannotEraseAnotherStore() {
        val fresh = penny.copy(validUntil = 20)
        assertEquals(setOf(lidl, fresh), mergeEditions(listOf(lidl, fresh), listOf(penny)))
    }

    @Test fun retainCurrentUntilNextEditionStarts() {
        val next = lidl.copy(validFrom = 11, validUntil = 20)
        assertEquals(setOf(lidl, next), mergeEditions(listOf(lidl), listOf(next)))
    }

    @Test fun useStoreEvenWhenLogoIsMissing() {
        val red = PixelBox(1, 1, 50, 20)
        val rows = listOf(OcrLine("8,99", 19f, red), OcrLine("6 , 49", 35f, null))
        assertEquals(6.49, PriceTagSelector.select(rows, StoreHint.LIDL) { error("culoare inutilă") }!!.candidate.value, 0.001)
        assertEquals(8.99, PriceTagSelector.select(rows, StoreHint.PENNY) { 0.7f }!!.candidate.value, 0.001)
    }
}
