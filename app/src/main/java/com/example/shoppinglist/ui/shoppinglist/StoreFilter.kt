package com.example.shoppinglist.ui.shoppinglist

import com.example.shoppinglist.data.ShoppingItem
import com.example.shoppinglist.data.TargetStore
import com.example.shoppinglist.data.lineTotal

/** Filtrul de magazin din lista de cumpărături. [targetStore] null înseamnă toate magazinele. */
enum class StoreFilter(val label: String, val targetStore: TargetStore?) {
    ALL("Toate", null),
    LIDL("Lidl", TargetStore.LIDL),
    PENNY("Penny", TargetStore.PENNY);

    fun matches(item: ShoppingItem): Boolean = targetStore == null || item.targetStore == targetStore
}

/** Articolele vizibile pentru filtrul dat. */
fun List<ShoppingItem>.visibleFor(selected: StoreFilter): List<ShoppingItem> =
    filter(selected::matches)

/** Totalul estimat al tuturor produselor din magazinul selectat, bifate sau nu. */
fun estimatedTotalFor(items: List<ShoppingItem>, selected: StoreFilter): Double =
    items.filter { selected.matches(it) }.sumOf { it.lineTotal }

/** Subtotalul produselor bifate (în coș), din magazinul selectat. */
fun boughtTotalFor(items: List<ShoppingItem>, selected: StoreFilter): Double =
    items.filter { it.isBought && selected.matches(it) }.sumOf { it.lineTotal }
