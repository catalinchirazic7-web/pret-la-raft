package com.example.shoppinglist.data

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow

@OptIn(ExperimentalCoroutinesApi::class)
class ShoppingRepository(
    private val catalogDao: CatalogDao,
    private val shoppingDao: ShoppingDao,
    private val priceObservationDao: PriceObservationDao,
) {

    fun observeShoppingItems(): Flow<List<ShoppingItem>> = shoppingDao.observeItems()

    fun searchCatalog(query: String, store: TargetStore?): Flow<List<CatalogProduct>> =
        catalogDao.searchProducts(escapeLike(query.trim()), SUGGESTION_LIMIT, store?.name, System.currentTimeMillis())

    fun observeEditions() = catalogDao.observeEditions()

    /**
     * Ofertele valabile „acum”. Momentul se reactualizează periodic, astfel încât o ofertă
     * care expiră cât timp aplicația e deschisă dispare fără să fie nevoie de repornire.
     */
    fun observeActiveProducts(): Flow<List<CatalogProduct>> =
        flow {
            while (true) {
                emit(System.currentTimeMillis())
                delay(CLOCK_TICK_MS)
            }
        }.flatMapLatest { now -> catalogDao.observeActive(now) }

    /** Înregistrează un preț scanat, ca să poată fi comparat la scanările următoare. */
    suspend fun recordScan(store: TargetStore, title: String, price: Double) {
        priceObservationDao.insert(
            PriceObservation(
                titleKey = priceTitleKey(title),
                title = title,
                targetStore = store,
                price = price,
                scannedAt = System.currentTimeMillis(),
            ),
        )
    }

    /** Ultima scanare a unui produs în magazinul dat, sau null dacă nu a fost scanat niciodată. */
    suspend fun lastScanFor(store: TargetStore, title: String): PriceObservation? =
        priceObservationDao.latest(priceTitleKey(title), store)

    suspend fun addItem(item: ShoppingItem): Long = shoppingDao.insert(item)

    suspend fun setBought(id: Long, isBought: Boolean) {
        shoppingDao.setBought(id, isBought)
    }

    suspend fun deleteItem(id: Long) {
        shoppingDao.deleteById(id)
    }

    fun observeShoppingItem(id: Long): Flow<ShoppingItem?> = shoppingDao.observeItem(id)

    suspend fun setQuantity(id: Long, quantity: Int) {
        shoppingDao.setQuantity(id, quantity)
    }

    /** Reinserează un articol șters (anularea ștergerii), cu același id. */
    suspend fun restoreItem(item: ShoppingItem) {
        shoppingDao.insert(item)
    }

    suspend fun catalogPriceFor(catalogProductId: Long): Double? = catalogDao.getPrice(catalogProductId)

    fun observeCartTotal(store: TargetStore): Flow<Double> = shoppingDao.observeCartTotal(store)

    fun observeRecentCart(store: TargetStore, limit: Int): Flow<List<ShoppingItem>> =
        shoppingDao.observeRecentCart(store, limit)

    /** Adaugă direct în coș un produs scanat de pe raft, în cantitatea dată. */
    suspend fun addToCart(store: TargetStore, title: String, price: Double, quantity: Int): Long =
        shoppingDao.insert(
            ShoppingItem(
                title = title,
                targetStore = store,
                estimatedPrice = price,
                quantity = quantity,
                isBought = true,
            ),
        )

    /** Marchează în coș un articol existent, cu denumirea, prețul unitar și cantitatea confirmate. */
    suspend fun markInCart(store: TargetStore, id: Long, title: String, price: Double, quantity: Int) {
        check(shoppingDao.updateCartItem(store, id, title, price, quantity) == 1)
    }

    private fun escapeLike(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

    private companion object {
        const val SUGGESTION_LIMIT = 8
        const val CLOCK_TICK_MS = 60 * 60 * 1000L
    }
}
