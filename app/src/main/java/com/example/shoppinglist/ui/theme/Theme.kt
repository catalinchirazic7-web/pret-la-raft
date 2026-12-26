package com.example.shoppinglist.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Day = lightColorScheme(
    primary = Jade, onPrimary = Color.White, primaryContainer = Lime, onPrimaryContainer = Pine,
    secondary = Pine, onSecondary = Color.White,
    secondaryContainer = Color(0xFFDBEFE6), onSecondaryContainer = Pine,
    tertiary = Color(0xFF855321), onTertiary = Color.White,
    surface = Color.White, onSurface = Ink, background = Mist, onBackground = Ink,
    surfaceVariant = Color(0xFFE6EEE7), onSurfaceVariant = Color(0xFF50645D),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF8FBF7),
    surfaceContainer = Mist, surfaceContainerHigh = Color(0xFFEBF2ED),
    surfaceContainerHighest = Color(0xFFE4EDE6),
    outline = Color(0xFF71837B), outlineVariant = Color(0xFFD3DFD7),
    inverseSurface = Pine, inverseOnSurface = Color.White, inversePrimary = Lime,
)

private val Night = darkColorScheme(
    primary = Lime, onPrimary = Pine, primaryContainer = Pine, onPrimaryContainer = Lime,
    secondary = Color(0xFF9CE0C7), onSecondary = Pine,
    secondaryContainer = Color(0xFF245346), onSecondaryContainer = Color(0xFFCEFAE8),
    surface = Color(0xFF162B25), onSurface = Color(0xFFF0F7F1),
    background = Color(0xFF0B1916), onBackground = Color(0xFFF0F7F1),
    surfaceVariant = Color(0xFF233F36), onSurfaceVariant = Color(0xFFB5CCC0),
    surfaceContainerLowest = Color(0xFF0B1916), surfaceContainerLow = Color(0xFF13231E),
    surfaceContainer = Color(0xFF1A312A), surfaceContainerHigh = Color(0xFF203B32),
    surfaceContainerHighest = Color(0xFF2A463C),
    outline = Color(0xFF90A99E), outlineVariant = Color(0xFF38544A),
)

@Composable
fun ShoppingListTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) Night else Day,
        typography = Typography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(12.dp), small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}
