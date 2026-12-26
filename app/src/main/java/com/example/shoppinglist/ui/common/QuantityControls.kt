package com.example.shoppinglist.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Rând de cantități rapide (×1, ×6, ×12, ×24); [selected] este cantitatea curentă. */
@Composable
fun QuantityPresetRow(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        QUANTITY_PRESETS.forEach { preset ->
            FilterChip(
                selected = selected == preset,
                onClick = { onSelect(preset) },
                label = { Text("×$preset") },
            )
        }
    }
}

/** Butoane − și + pentru ajustarea cantității, între [MIN_QUANTITY] și [MAX_QUANTITY]. */
@Composable
fun QuantityStepper(
    quantity: Int,
    onChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainer, CircleShape), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = { onChange(quantity - 1) },
            enabled = quantity > MIN_QUANTITY,
            modifier = Modifier.semantics { contentDescription = "Scade cantitatea" },
        ) {
            Text("−", style = MaterialTheme.typography.titleLarge)
        }
        Text(
            text = quantity.toString(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 28.dp),
        )
        IconButton(
            onClick = { onChange(quantity + 1) },
            enabled = quantity < MAX_QUANTITY,
            modifier = Modifier.semantics { contentDescription = "Crește cantitatea" },
        ) {
            Text("+", style = MaterialTheme.typography.titleLarge)
        }
    }
}
