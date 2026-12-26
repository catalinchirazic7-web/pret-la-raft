package com.example.shoppinglist.ui.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.shoppinglist.R
import com.example.shoppinglist.ui.prices.packFrom
import com.example.shoppinglist.data.CatalogProduct
import com.example.shoppinglist.ui.common.CardShape
import com.example.shoppinglist.ui.common.MIN_QUANTITY
import com.example.shoppinglist.ui.common.QuantityPresetRow
import com.example.shoppinglist.ui.common.StoreFilterRow
import com.example.shoppinglist.ui.common.badgeColor
import com.example.shoppinglist.ui.common.formatLei
import com.example.shoppinglist.ui.common.formatValidUntil
import com.example.shoppinglist.ui.shoppinglist.StoreFilter
import kotlinx.coroutines.delay

/** Tab-ul „Oferte & Cataloage”: categorii și produsele valabile. */
@Composable
fun CatalogScreen(
    viewModel: CatalogViewModel,
    storeFilter: StoreFilter,
    onStore: (StoreFilter) -> Unit,
    syncStatus: String,
    refresh: (Boolean) -> Unit,
    onAddToList: (CatalogProduct, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val loaded by viewModel.editions.collectAsState()
    val editions = loaded.orEmpty()
    val selected by viewModel.category.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            refresh(false)
            delay(60_000)
        }
    }
    val products = remember(editions, selected, now, storeFilter) {
        editions.filter {
            it.validUntil >= now &&
                (storeFilter.targetStore == null || it.storeName.toTargetStore() == storeFilter.targetStore) &&
                (selected == CatalogCategory.ALL || CatalogCategory.of(it.category, it.title) == selected)
        }.sortedBy { it.validFrom > now }.groupBy { it.storeName }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Revista săptămânii", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(syncStatus, style = MaterialTheme.typography.bodySmall)
            }
            FilledTonalIconButton(onClick = { refresh(true) }) {
                Icon(painterResource(R.drawable.ic_refresh), "Actualizează ofertele")
            }
        }
        if (loaded == null) {
            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth().padding(16.dp))
            return@Column
        }
        StoreFilterRow(storeFilter, onStore) { option ->
            editions.count { it.validUntil >= now &&
                (option.targetStore == null || it.storeName.toTargetStore() == option.targetStore) }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(items = CatalogCategory.entries, key = { it.name }) { category ->
                FilterChip(
                    selected = category == selected,
                    onClick = { viewModel.selectCategory(category) },
                    label = { Text("${category.emoji} ${category.label}") },
                )
            }
        }

        if (products.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Nu există oferte valabile în această categorie.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                products.forEach { (store, rows) ->
                    item(key = store.name) {
                        Row(Modifier.fillMaxWidth().background(store.badgeColor(), CardShape).padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(store.displayName, color = Color.White, fontWeight = FontWeight.Bold)
                            Text("${rows.size} oferte", color = Color.White)
                        }
                    }
                    val (active, upcoming) = rows.partition { it.validFrom <= now }
                    items(active, key = { it.id }) { product ->
                        ProductCard(product, false) { quantity -> onAddToList(product, quantity) }
                    }
                    if (upcoming.isNotEmpty()) {
                        item { Text("În curând", fontWeight = FontWeight.Bold) }
                        items(upcoming.sortedBy { it.validFrom }, key = { it.id }) { product ->
                            ProductCard(product, true) { }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductCard(
    product: CatalogProduct,
    upcoming: Boolean,
    onAddToList: (Int) -> Unit,
) {
    var quantity by rememberSaveable(product.id) { mutableIntStateOf(MIN_QUANTITY) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(product.category, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(product.title.trimStart('*', ' '), style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                val period = if (upcoming) {
                    "Din ${product.validFrom.formatValidUntil()}\npână la ${product.validUntil.formatValidUntil()}"
                } else "Până la ${product.validUntil.formatValidUntil()}"
                Text(period, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(horizontalAlignment = Alignment.End) {
                    Text(product.price.formatLei(), style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary)
                    packFrom(product.title)?.let {
                        Text("${it.rate(product.price).formatLei()}/${it.measure.base}",
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (!upcoming) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuantityPresetRow(quantity, { quantity = it }, Modifier.weight(1f))
                    Button(onClick = { onAddToList(quantity) }, shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.height(48.dp)) {
                        Text(if (quantity > MIN_QUANTITY) "+ $quantity buc." else "+ Adaugă")
                    }
                }
            }
        }
    }
}
