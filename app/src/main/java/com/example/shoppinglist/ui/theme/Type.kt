package com.example.shoppinglist.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) =
    TextStyle(fontFamily = FontFamily.SansSerif, fontSize = size.sp, lineHeight = line.sp,
        fontWeight = weight, letterSpacing = tracking.sp)

val Typography = Typography(
    headlineLarge = style(34, 40, FontWeight.ExtraBold, -1.2),
    headlineSmall = style(25, 30, FontWeight.Bold, -0.7),
    titleLarge = style(22, 28, FontWeight.Bold, -0.6),
    titleMedium = style(17, 22, FontWeight.SemiBold, -0.2),
    titleSmall = style(15, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 22, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(13, 18, FontWeight.Normal),
    labelLarge = style(14, 18, FontWeight.Bold),
    labelMedium = style(12, 16, FontWeight.SemiBold, 0.2),
)
