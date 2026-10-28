package com.example.shoppinglist.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Articol din listă sau din coș. [estimatedPrice] este prețul unitar (cel de pe raft),
 * iar [quantity] numărul de bucăți cumpărate (ex. un bax de 6 sticle).
 */
@Entity(
    tableName = "shopping_items",
    foreignKeys = [
        ForeignKey(
            entity = CatalogProduct::class,
            parentColumns = ["id"],
            childColumns = ["catalogProductId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["catalogProductId"])],
)
data class ShoppingItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetStore: TargetStore = TargetStore.GENERAL,
    val estimatedPrice: Double = 0.0,
    @ColumnInfo(defaultValue = "1") val quantity: Int = 1,
    val isBought: Boolean = false,
    val catalogProductId: Long? = null,
)

/** Totalul liniei: prețul unitar înmulțit cu cantitatea. */
val ShoppingItem.lineTotal: Double
    get() = estimatedPrice * quantity
