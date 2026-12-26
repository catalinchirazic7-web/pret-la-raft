package com.example.shoppinglist.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.shoppinglist.ui.shoppinglist.StoreFilter
import com.example.shoppinglist.ui.theme.Pine

@Composable
fun StoreFilterRow(
    selected: StoreFilter,
    onSelect: (StoreFilter) -> Unit,
    count: ((StoreFilter) -> Int)? = null,
) {
    val shape = MaterialTheme.shapes.small
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
        .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium)
        .padding(4.dp).selectableGroup()) {
        StoreFilter.entries.forEach { option ->
            val active = option == selected
            val fill = option.targetStore?.badgeColor() ?: Pine
            Box(Modifier.weight(1f).clip(shape)
                .background(if (active) fill else Color.Transparent)
                .selectable(active, role = Role.Tab, onClick = { onSelect(option) })
                .heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                val suffix = count?.let { "  " + it(option) }.orEmpty()
                Text(option.label + suffix, style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
