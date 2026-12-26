package com.example.shoppinglist.data

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeParseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException

sealed interface CatalogImportResult {
    data object AlreadyActive : CatalogImportResult
    data class Imported(val count: Int, val skipped: Int) : CatalogImportResult
    data class Failed(val reason: String) : CatalogImportResult
}

/** Sincronizează ofertele fără a schimba identificatorii produselor păstrate. */
class CatalogImporter(
    private val context: Context,
    private val database: AppDatabase,
    private val store: CatalogJsonStore,
) {

    suspend fun importIfNeeded(nowMillis: Long = System.currentTimeMillis()): CatalogImportResult =
        withContext(Dispatchers.IO) {
            val catalogDao = database.catalogDao()
            try {
                val bundled = parse(store.readAssetJson(), nowMillis).products
                val downloaded = try {
                    store.readCachedJson()?.let { parse(it, nowMillis).products }.orEmpty()
                } catch (e: JSONException) {
                    Log.w(TAG, "Copie invalidă", e)
                    emptyList()
                }
                database.withTransaction {
                    catalogDao.deleteExpired(nowMillis)
                    val current = catalogDao.snapshot()
                    val offers = mergeEditions(current, bundled, downloaded)
                    database.priceObservationDao().archive(offers.filter { it.validFrom <= nowMillis }.map {
                        FlyerPrice(it.storeName.toTargetStore(), it.title, it.price,
                            it.validFrom.takeIf { date -> date > 0 } ?: nowMillis, it.validUntil)
                    })
                    val existing = current.associateBy { it.copy(id = 0) }
                    val additions = offers.filterNot(existing::containsKey)
                    val removed = current.filter { it.copy(id = 0) !in offers }
                    removed.forEach { catalogDao.removeOffer(it.id) }
                    if (additions.isNotEmpty()) catalogDao.insertProducts(additions)
                    if (removed.isEmpty() && additions.isEmpty()) CatalogImportResult.AlreadyActive
                    else CatalogImportResult.Imported(additions.size, 0)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: JSONException) {
                Log.e(TAG, "Catalogul are un format invalid", e)
                CatalogImportResult.Failed("Catalogul are un format invalid.")
            } catch (e: Exception) {
                Log.e(TAG, "Importul catalogului a eșuat", e)
                CatalogImportResult.Failed("Importul catalogului a eșuat.")
            }
        }

    private data class ParsedCatalog(val products: List<CatalogProduct>, val skipped: Int)

    private fun parse(json: String, nowMillis: Long): ParsedCatalog {
        val array = JSONArray(json)
        val products = ArrayList<CatalogProduct>(array.length())
        var skipped = 0
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            val storeName = parseStore(item.getString("storeName"))
            val validUntil = parseValidUntil(item.getString("validUntil"))
            if (storeName == null || validUntil == null) {
                Log.w(TAG, "Intrare ignorată la indexul $index: magazin sau dată invalidă")
                skipped++
                continue
            }
            if (validUntil < nowMillis) {
                skipped++
                continue
            }
            val start = item.optString("validFrom").takeUnless { it.isBlank() || it == "null" }
                ?.let { LocalDate.parse(it).atStartOfDay(BUCHAREST).toInstant().toEpochMilli() } ?: 0L
            if (start > validUntil) throw JSONException("Interval invalid")
            products += CatalogProduct(
                validFrom = start,
                storeName = storeName,
                title = item.getString("title"),
                price = item.getDouble("price"),
                category = item.optString("category", DEFAULT_CATEGORY),
                validUntil = validUntil,
            )
        }
        return ParsedCatalog(products, skipped)
    }

    private fun parseStore(value: String): CatalogStore? =
        CatalogStore.entries.firstOrNull { it.displayName.equals(value, ignoreCase = true) }

    /** Data din JSON (yyyy-MM-dd) este valabilă până la sfârșitul ei, ora României. */
    private fun parseValidUntil(value: String): Long? =
        try {
            LocalDate.parse(value)
                .atTime(23, 59, 59)
                .atZone(BUCHAREST)
                .toInstant()
                .toEpochMilli()
        } catch (e: DateTimeParseException) {
            null
        }

    private companion object {
        const val TAG = "CatalogImporter"
        const val DEFAULT_CATEGORY = "Generale"
        val BUCHAREST: ZoneId = ZoneId.of("Europe/Bucharest")
    }
}

internal fun mergeEditions(vararg sources: List<CatalogProduct>): Set<CatalogProduct> =
    CatalogStore.entries.flatMap { store ->
        val editions = sources.map { source -> source.filter { it.storeName == store } }
        val newest = editions.asReversed().maxWith(
            compareBy<List<CatalogProduct>> { rows -> rows.maxOfOrNull { it.validUntil } ?: 0L }
                .thenBy { rows -> rows.any { it.validFrom > 0 } },
        )
        val starts = newest.minOfOrNull { it.validFrom } ?: 0L
        newest + editions.flatten().filter { it.validUntil < starts }
    }.map { it.copy(id = 0) }.toSet()
