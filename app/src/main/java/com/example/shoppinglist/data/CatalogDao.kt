package com.example.shoppinglist.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProducts(products: List<CatalogProduct>): List<Long>

    /** Numără ofertele încă valabile la momentul [now] (milisecunde epoch). */
    @Query("SELECT COUNT(*) FROM catalog_products WHERE validUntil >= :now")
    suspend fun countActiveProducts(now: Long): Int

    @Query("SELECT * FROM catalog_products WHERE validFrom <= :now AND validUntil >= :now ORDER BY title")
    fun observeActive(now: Long): Flow<List<CatalogProduct>>

    @Query("SELECT price FROM catalog_products WHERE id = :id")
    suspend fun getPrice(id: Long): Double?

    @Query("DELETE FROM catalog_products WHERE validUntil < :now")
    suspend fun deleteExpired(now: Long): Int

    @Query("SELECT * FROM catalog_products ORDER BY storeName, title")
    fun observeEditions(): Flow<List<CatalogProduct>>

    @Query("SELECT * FROM catalog_products")
    suspend fun snapshot(): List<CatalogProduct>

    @Query("DELETE FROM catalog_products WHERE id = :id")
    suspend fun removeOffer(id: Long)

    /**
     * Caută produse după titlu (fără diferențiere între majuscule/minuscule pentru caractere ASCII).
     * Parametrul [query] trebuie escapat pentru LIKE înainte de apel (vezi ShoppingRepository).
     */
    @Query(
        """
        SELECT * FROM catalog_products
        WHERE (:store IS NULL OR storeName = :store) AND validFrom <= :now AND validUntil >= :now
          AND title LIKE '%' || :query || '%' ESCAPE '\'
        ORDER BY title
        LIMIT :limit
        """
    )
    fun searchProducts(query: String, limit: Int, store: String?, now: Long): Flow<List<CatalogProduct>>
}
