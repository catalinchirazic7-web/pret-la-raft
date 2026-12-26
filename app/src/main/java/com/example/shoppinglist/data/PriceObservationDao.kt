package com.example.shoppinglist.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface PriceObservationDao {

    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun archive(prices: List<FlyerPrice>)

    @Query("""
        SELECT targetStore AS store, COALESCE(title, titleKey) AS title, price,
            scannedAt AS observedAt, NULL AS untilMillis FROM price_observations
        UNION ALL
        SELECT store, title, price, fromMillis AS observedAt, untilMillis FROM flyer_prices
        ORDER BY observedAt DESC
    """)
    fun history(): kotlinx.coroutines.flow.Flow<List<HistoryLine>>

    @Insert
    suspend fun insert(observation: PriceObservation): Long

    /** Ultima scanare a aceluiași produs în același magazin, sau null dacă nu există. */
    @Query(
        """
        SELECT * FROM price_observations
        WHERE titleKey = :titleKey AND targetStore = :store
        ORDER BY scannedAt DESC
        LIMIT 1
        """
    )
    suspend fun latest(titleKey: String, store: TargetStore): PriceObservation?
}
