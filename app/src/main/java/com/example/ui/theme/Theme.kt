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

private val LightColors = lightColorScheme(
    primary = Emerald800,
    onPrimary = Color.White,
    primaryContainer = PixMint100,
    onPrimaryContainer = Emerald900,
    secondary = PixTeal500,
    onSecondary = Color.White,
    secondaryContainer = PixMint50,
    onSecondaryContainer = Emerald800,
    tertiary = PixTeal400,
    onTertiary = Emerald950,
    background = SurfaceLightBg,
    onBackground = TextLightPrimary,
    surface = SurfaceLightCard,
    onSurface = TextLightPrimary,
    surfaceVariant = SurfaceLightVariant,
    onSurfaceVariant = TextLightSecondary,
    outline = OutlineLight,
    outlineVariant = SurfaceLightVariant,
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorBgLight,
    onErrorContainer = StatusError
)

private val DarkColors = darkColorScheme(
    primary = PixMint300,
    onPrimary = Emerald950,
    primaryContainer = Emerald700,
    onPrimaryContainer = PixMint100,
    secondary = PixTeal400,
    onSecondary = Emerald950,
    secondaryContainer = Emerald800,
    onSecondaryContainer = PixMint100,
    tertiary = PixTeal500,
    onTertiary = Color.White,
    background = SurfaceDarkBg,
    onBackground = TextDarkPrimary,
    surface = SurfaceDarkCard,
    onSurface = TextDarkPrimary,
    surfaceVariant = SurfaceDarkVariant,
    onSurfaceVariant = TextDarkSecondary,
    outline = OutlineDark,
    outlineVariant = SurfaceDarkVariant,
    error = Color(0xFFF87171),
    onError = StatusErrorBgDark,
    errorContainer = StatusErrorBgDark,
    onErrorContainer = Color(0xFFFECACA)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CredPixTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
