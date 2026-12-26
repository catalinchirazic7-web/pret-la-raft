package com.example.shoppinglist.data

import androidx.room.Entity

@Entity(tableName = "flyer_prices", primaryKeys = ["store", "title", "untilMillis", "price"])
data class FlyerPrice(
    val store: TargetStore,
    val title: String,
    val price: Double,
    val fromMillis: Long,
    val untilMillis: Long,
)

data class HistoryLine(
    val store: TargetStore,
    val title: String,
    val price: Double,
    val observedAt: Long,
    val untilMillis: Long?,
)
