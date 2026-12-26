package com.example.shoppinglist.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.Normalizer
import java.util.Locale

/** Un preț citit de scaner la raft, păstrat ca să se poată compara cu scanările următoare. */
@Entity(tableName = "price_observations")
data class PriceObservation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Denumirea normalizată (vezi [priceTitleKey]), ca variantele de scriere să se potrivească. */
    val titleKey: String,
    val targetStore: TargetStore,
    val price: Double,
    /** Momentul scanării, în milisecunde epoch. */
    val scannedAt: Long,
    val title: String? = null,
)

/** Cheia de comparare a denumirilor: litere mici, fără diacritice și fără semne de punctuație. */
fun priceTitleKey(title: String): String {
    val plain = Normalizer.normalize(title.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
    return plain.split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.joinToString(" ")
}
