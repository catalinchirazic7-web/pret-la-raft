package com.example.shoppinglist.ui.shoppinglist

import com.example.shoppinglist.data.ShoppingItem
import com.example.shoppinglist.data.TargetStore
import com.example.shoppinglist.data.lineTotal

/** Articolele unui magazin din listă, cu subtotalul lor estimat. */
data class ShoppingSection(
    val store: TargetStore,
    val items: List<ShoppingItem>,
    val total: Double,
)

/**
 * Grupează articolele pe magazin, în ordinea în care apar în listă (cea deja sortată din Room).
 * În cadrul fiecărui grup, ordinea articolelor se păstrează.
 */
fun List<ShoppingItem>.bySection(): List<ShoppingSection> =
    groupBy { it.targetStore }.map { (store, items) ->
        ShoppingSection(store = store, items = items, total = items.sumOf { it.lineTotal })
    }

/** Depășirea bugetului: adevărat doar dacă există un buget și totalul îl depășește. */
fun isOverBudget(total: Double, budget: Double?): Boolean = budget != null && total > budget
