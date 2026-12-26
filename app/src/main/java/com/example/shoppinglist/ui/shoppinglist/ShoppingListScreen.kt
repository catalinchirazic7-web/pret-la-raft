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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.shoppinglist.R
import com.example.shoppinglist.data.CatalogProduct
import com.example.shoppinglist.data.ShoppingItem
import com.example.shoppinglist.data.lineTotal
import com.example.shoppinglist.ui.common.CardShape
import com.example.shoppinglist.ui.common.QuantityStepper
import com.example.shoppinglist.ui.common.StoreFilterRow
import com.example.shoppinglist.ui.common.badgeColor
import com.example.shoppinglist.ui.common.formatLei
import com.example.shoppinglist.ui.scanner.parseManualPrice
import com.example.shoppinglist.ui.theme.Lime
import com.example.shoppinglist.ui.theme.Pine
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

        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Lista mea", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            Text("Prețuri", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.width(8.dp))
            Switch(checked = uiState.showPrices, onCheckedChange = viewModel::setShowPrices,
                modifier = Modifier.semantics { contentDescription = "Afișează prețurile" })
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
                contentPadding = PaddingValues(bottom = 12.dp),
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
    val accent = if (budgetExceeded) Color(0xFFFFBCAB) else Lime
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        shape = CardShape, color = Pine, contentColor = Color.White,
    ) {
        Column(Modifier.clickable(onClickLabel = "Editează bugetul", onClick = onEditBudget)
            .padding(horizontal = 18.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Total estimat", style = MaterialTheme.typography.labelMedium)
                    AnimatedContent(targetState = total, label = "estimatedTotal") { value ->
                        Text(value.formatLei(), style = MaterialTheme.typography.headlineSmall, color = accent)
                    }
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                    Text(if (allBought) "Coș complet" else "În coș", style = MaterialTheme.typography.labelMedium)
                    Text(boughtTotal.formatLei(), style = MaterialTheme.typography.titleMedium)
                }
            }
            if (budget != null && budget > 0) {
                Spacer(Modifier.size(8.dp))
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { (total / budget).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(), color = accent, trackColor = Color.White.copy(alpha = 0.18f),
                )
            }
            Spacer(Modifier.size(6.dp))
            val label = when {
                budget == null -> "+  Setează bugetul"
                budgetExceeded -> "Buget ${budget.formatLei()} · depășit cu ${(total - budget).formatLei()}"
                else -> "Buget ${budget.formatLei()} · disponibil ${(budget - total).formatLei()}"
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = accent)
        }
    }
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
                placeholder = { Text("Caută sau adaugă") },
                shape = MaterialTheme.shapes.medium,
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAddTyped() }),
            )
            Spacer(modifier = Modifier.width(8.dp))
            FilledIconButton(
                modifier = Modifier.size(56.dp), shape = MaterialTheme.shapes.medium,
                onClick = onAddTyped,
                enabled = query.isNotBlank(),
            ) {
                Icon(painterResource(R.drawable.ic_plus), "Adaugă produs")
            }
        }

        Column(Modifier.heightIn(max = 170.dp).verticalScroll(rememberScrollState())) {
            suggestions.forEach { product ->
                SuggestionRow(product, showPrices) { onSuggestionClick(product) }
            }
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
        colors = CardDefaults.cardColors(containerColor = if (item.isBought)
            MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface),
    ) {
        Column(Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = item.isBought, onCheckedChange = { onToggle() })
                Column(Modifier.weight(1f).clickable(onClick = onToggle)) {
                    Text(item.title.trimStart('*', ' '), style = MaterialTheme.typography.titleMedium, color = titleColor,
                        textDecoration = if (item.isBought) TextDecoration.LineThrough else TextDecoration.None)
                    val price = if (showPrices && item.quantity > 1 && item.estimatedPrice > 0)
                        " · ${item.estimatedPrice.formatLei()} / buc." else ""
                    Text(item.targetStore.displayName + price, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDelete) {
                    Icon(painterResource(R.drawable.ic_trash), "Șterge ${item.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.size(6.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onScan) {
                    Icon(painterResource(R.drawable.ic_scan), "Deschide scanerul", tint = MaterialTheme.colorScheme.primary)
                }
                QuantityStepper(item.quantity, onQuantityChange)
                if (showPrices && item.estimatedPrice > 0) {
                    Text(item.lineTotal.formatLei(), modifier = Modifier.weight(1f).padding(end = 6.dp),
                        textAlign = TextAlign.End, style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary)
                }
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
        Icon(painterResource(R.drawable.ic_bag), null,
            Modifier.size(76.dp).background(Lime, CircleShape).padding(18.dp), tint = Pine)
        Spacer(modifier = Modifier.size(12.dp))
        Text(
            text = "Adaugă primul produs sau alege ceva din Oferte.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
