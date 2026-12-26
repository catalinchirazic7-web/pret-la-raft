package com.example.shoppinglist.ui.common

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.shoppinglist.data.CatalogStore
import com.example.shoppinglist.data.TargetStore

val AppBackground: Color
    @androidx.compose.runtime.Composable get() = androidx.compose.material3.MaterialTheme.colorScheme.background
val CardShape = RoundedCornerShape(20.dp)

private val LidlBadge = Color(0xFF0050AA)
private val PennyBadge = Color(0xFFCC0000)

fun CatalogStore.badgeColor(): Color = when (this) {
    CatalogStore.LIDL -> LidlBadge
    CatalogStore.PENNY -> PennyBadge
}

/** Culoarea pentru acțiunile de confirmare („sunt de acord”, „salvat”). */
val SuccessGreen = com.example.shoppinglist.ui.theme.Jade

private val GeneralBadge = Color(0xFF6B7280)

fun TargetStore.badgeColor(): Color = when (this) {
    TargetStore.LIDL -> LidlBadge
    TargetStore.PENNY -> PennyBadge
    TargetStore.GENERAL -> GeneralBadge
}
