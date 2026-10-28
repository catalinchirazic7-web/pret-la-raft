package com.example.shoppinglist.ui.shoppinglist

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.shoppinglist.data.CatalogProduct
import com.example.shoppinglist.data.ShoppingItem
import com.example.shoppinglist.data.lineTotal
import com.example.shoppinglist.ui.common.CardShape
import com.example.shoppinglist.ui.common.QuantityStepper
import com.example.shoppinglist.ui.common.SuccessGreen
import com.example.shoppinglist.ui.common.badgeColor
import com.example.shoppinglist.ui.common.formatLei
import com.example.shoppinglist.ui.scanner.parseManualPrice
import java.util.Locale

/** Conținutul tab-ului „Lista mea”. Bara de sus și totalul sunt în scheletul aplicației. */
@Composable
fun ShoppingListContent(
    uiState: ShoppingListUiState,
    viewModel: ShoppingListViewModel,
    onScanItem: (ShoppingItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        StoreFilterRow(
            selected = uiState.storeFilter,
            onSelect = viewModel::onStoreFilterSelected,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { viewModel.setShowPrices(!uiState.showPrices) }
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = uiState.showPrices,
                onCheckedChange = viewModel::setShowPrices,
            )
            Text(
                text = "Afișează prețurile",
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        QuickAddSection(
            query = uiState.query,
            suggestions = uiState.suggestions,
            showPrices = uiState.showPrices,
            onQueryChange = viewModel::onQueryChanged,
            onAddTyped = viewModel::addTypedItem,
            onSuggestionClick = viewModel::addFromCatalog,
        )

        uiState.errorMessage?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = viewModel::dismissError)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }

        if (uiState.items.isEmpty()) {
            EmptyState(modifier = Modifier.weight(1f))
        } else {
            // Pe „Toate” fiecare magazin are antet cu subtotal; pe un singur magazin antetul nu mai e necesar.
            val showHeaders = uiState.storeFilter == StoreFilter.ALL
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                uiState.sections.forEach { section ->
                    if (showHeaders) {
                        item(key = "header-${section.store.name}") {
                            SectionHeader(section = section, showPrices = uiState.showPrices)
                        }
                    }
                    items(items = section.items, key = { it.id }) { item ->
                        ShoppingItemCard(
                            item = item,
                            showPrices = uiState.showPrices,
                            onToggle = { viewModel.toggleBought(item) },
                            onScan = { onScanItem(item) },
                            onDelete = { viewModel.deleteItem(item) },
                            onQuantityChange = { quantity -> viewModel.changeQuantity(item, quantity) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreFilterRow(
    selected: StoreFilter,
    onSelect: (StoreFilter) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        StoreFilter.entries.forEach { filter ->
            FilterChip(
                selected = filter == selected,
                onClick = { onSelect(filter) },
                label = { Text(filter.label) },
            )
        }
    }
}

/**
 * Bara de total afișată deasupra barei de navigare: totalul estimat, subtotalul bifatelor,
 * bugetul (apăsabil, pentru editare) și mesajul când coșul este complet.
 */
@Composable
fun ShoppingTotalBar(
    total: Double,
    boughtTotal: Double,
    budget: Double?,
    budgetExceeded: Boolean,
    allBought: Boolean,
    onEditBudget: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color.White,
        tonalElevation = 3.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Total estimat",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                AnimatedContent(targetState = total, label = "estimatedTotal") { value ->
                    Text(
                        text = value.formatLei(),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (budgetExceeded) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }
            Text(
                text = "Bifate (în coș): ${boughtTotal.formatLei()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            BudgetLine(
                total = total,
                budget = budget,
                budgetExceeded = budgetExceeded,
                onEditBudget = onEditBudget,
            )
            if (allBought) {
                Text(
                    text = "🎉 Coș complet!",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = SuccessGreen,
                )
            }
        }
    }
}

@Composable
private fun BudgetLine(
    total: Double,
    budget: Double?,
    budgetExceeded: Boolean,
    onEditBudget: () -> Unit,
) {
    val (text, color) = when {
        budget == null -> "Setează un buget" to MaterialTheme.colorScheme.primary
        budgetExceeded -> "Buget ${budget.formatLei()} · depășit cu ${(total - budget).formatLei()}" to
            MaterialTheme.colorScheme.error
        else -> "Buget ${budget.formatLei()} · mai ai ${(budget - total).formatLei()}" to
            MaterialTheme.colorScheme.onSurfaceVariant
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = color,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEditBudget)
            .padding(vertical = 4.dp),
    )
}

/** Dialogul de setare a bugetului; [current] null înseamnă că nu există buget încă. */
@Composable
fun BudgetDialog(
    current: Double?,
    onSave: (Double?) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by rememberSaveable { mutableStateOf(current?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()) }
    val value = parseManualPrice(text)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Buget pentru cumpărături") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Buget (lei), ex. 150") },
                singleLine = true,
                isError = text.isNotBlank() && value == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { value?.let(onSave) }, enabled = value != null) {
                Text("Salvează")
            }
        },
        dismissButton = {
            Row {
                if (current != null) {
                    TextButton(onClick = { onSave(null) }) { Text("Șterge") }
                }
                TextButton(onClick = onDismiss) { Text("Renunță") }
            }
        },
    )
}

@Composable
private fun QuickAddSection(
    query: String,
    suggestions: List<CatalogProduct>,
    showPrices: Boolean,
    onQueryChange: (String) -> Unit,
    onAddTyped: () -> Unit,
    onSuggestionClick: (CatalogProduct) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                label = { Text("Ce vrei să cumperi?") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAddTyped() }),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = onAddTyped,
                enabled = query.isNotBlank(),
            ) {
                Text("Adaugă")
            }
        }

        suggestions.forEach { product ->
            SuggestionRow(
                product = product,
                showPrices = showPrices,
                onClick = { onSuggestionClick(product) },
            )
        }
    }
}

@Composable
private fun SuggestionRow(
    product: CatalogProduct,
    showPrices: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = product.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (showPrices) {
                    "${product.storeName.displayName} · ${product.category}"
                } else {
                    product.storeName.displayName
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showPrices) {
            Text(
                text = product.price.formatLei(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/** Antetul unui magazin din listă, cu punctul colorat și subtotalul grupului. */
@Composable
private fun SectionHeader(
    section: ShoppingSection,
    showPrices: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(section.store.badgeColor(), CircleShape),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = section.store.displayName,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (showPrices) {
            Text(
                text = section.total.formatLei(),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ShoppingItemCard(
    item: ShoppingItem,
    showPrices: Boolean,
    onToggle: () -> Unit,
    onScan: () -> Unit,
    onDelete: () -> Unit,
    onQuantityChange: (Int) -> Unit,
) {
    val titleColor by animateColorAsState(
        targetValue = if (item.isBought) {
            MaterialTheme.colorScheme.onSurfaceVariant
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        label = "titleColor",
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = item.isBought,
                onCheckedChange = { onToggle() },
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = titleColor,
                    textDecoration = if (item.isBought) TextDecoration.LineThrough else TextDecoration.None,
                )
                Text(
                    text = if (showPrices && item.quantity > 1 && item.estimatedPrice > 0.0) {
                        "${item.targetStore.displayName} · ${item.estimatedPrice.formatLei()} / buc."
                    } else {
                        item.targetStore.displayName
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // Prețul liniei stă pe același rând cu cantitatea, ca titlul să aibă loc pe lățime.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    QuantityStepper(
                        quantity = item.quantity,
                        onChange = onQuantityChange,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    if (showPrices && item.estimatedPrice > 0.0) {
                        Text(
                            text = item.lineTotal.formatLei(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
            TextButton(
                onClick = onScan,
                modifier = Modifier.semantics { contentDescription = "Deschide scanerul" },
            ) {
                Text("📷")
            }
            TextButton(onClick = onDelete) {
                Text("Șterge")
            }
        }
    }
}

@Composable
private fun EmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text = "🛒", style = MaterialTheme.typography.displayMedium)
        Spacer(modifier = Modifier.size(12.dp))
        Text(
            text = "Lista este goală. Adaugă primul produs de mai sus sau caută în oferte.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
