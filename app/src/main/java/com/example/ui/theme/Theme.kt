package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = PetrolLight,
    onPrimary = DeepPetrolDark,
    primaryContainer = DeepPetrol,
    onPrimaryContainer = PetrolContainer,
    secondary = CoralLight,
    onSecondary = Color(0xFF3E1000),
    secondaryContainer = Color(0xFF5D210B),
    onSecondaryContainer = CoralAccentContainer,
    tertiary = AmberHighlight,
    background = NightCanvas,
    onBackground = NightTextPrimary,
    surface = NightSurface,
    onSurface = NightTextPrimary,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightTextSecondary,
    outline = NightOutline,
)

private val LightColorScheme = lightColorScheme(
    primary = DeepPetrol,
    onPrimary = Color.White,
    primaryContainer = PetrolContainer,
    onPrimaryContainer = OnPetrolContainer,
    secondary = CoralAccent,
    onSecondary = Color.White,
    secondaryContainer = CoralAccentContainer,
    onSecondaryContainer = OnCoralContainer,
    tertiary = AmberHighlight,
    background = WarmCanvas,
    onBackground = InkPrimary,
    surface = PureSurface,
    onSurface = InkPrimary,
    surfaceVariant = SoftSand,
    onSurfaceVariant = InkSecondary,
    outline = OutlineSubtle,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SouqPlusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content,
    )
}
