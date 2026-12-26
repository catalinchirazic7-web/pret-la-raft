package com.example.shoppinglist.data

import com.example.shoppinglist.ui.prices.*
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class PriceToolsTest {
    @Test fun multipackAndKilogram() {
        val a = packFrom("Iaurt 4 × 125 g")!!
        assertEquals(10.0, a.rate(5.0), 0.0001)
        assertEquals(-2.0, compareRates(a, 5.0, inputPack("1 kg")!!, 12.0)!!, 0.0001)
    }

    @Test fun decimalCommaAndVolumes() {
        assertEquals(4.0, inputPack("1,5 L")!!.rate(6.0), 0.0001)
        assertEquals(4.0, inputPack("50 cl")!!.rate(2.0), 0.0001)
        assertEquals(4.0, inputPack("500ml")!!.rate(2.0), 0.0001)
    }

    @Test fun rejectAmbiguousOrInvalidAmounts() {
        for (text in listOf("-5g", "0kg", "500", "20 g + 10 g", "1.5.0 l"))
            assertNull(inputPack(text))
        assertNull(packFrom("500g + 200 g"))
        assertNull(compareRates(inputPack("1kg")!!, 1.0, inputPack("1l")!!, 1.0))
    }

    @Test fun compareOnlySameSourceStoreAndProduct() {
        val latest = HistoryLine(TargetStore.LIDL, "Pâine", 4.0, 4L, null)
        val rows = listOf(latest, latest.copy(store = TargetStore.PENNY), latest.copy(untilMillis = 9),
            latest.copy(title = "PAINE", price = 6.0, observedAt = 1))
        assertEquals(mapOf(0 to -2.0), priceChanges(rows))
    }

    @Test fun onlyActiveEditions() {
        val now = Instant.parse("2026-12-26T10:00:00Z").toEpochMilli()
        val p = CatalogProduct(0, CatalogStore.PENNY, "Test", 4.0, "", now + 1000)
        val lidl = p.copy(storeName = CatalogStore.LIDL)
        assertEquals(setOf(CatalogStore.PENNY), activeEditions(listOf(p, lidl.copy(validFrom = now + 1),
            lidl.copy(validUntil = now - 1)), now).keys)
        assertEquals(2, activeEditions(listOf(p, lidl, lidl), now).size)
    }
}
