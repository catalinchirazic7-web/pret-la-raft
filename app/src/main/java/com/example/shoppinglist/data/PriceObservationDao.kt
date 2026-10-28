package com.example.shoppinglist.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface PriceObservationDao {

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
