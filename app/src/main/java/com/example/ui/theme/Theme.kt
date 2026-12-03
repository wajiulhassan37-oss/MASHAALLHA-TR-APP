package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = CorporateDarkPrimary,
    onPrimary = CorporateDarkOnPrimary,
    primaryContainer = CorporateDarkContainer,
    onPrimaryContainer = CorporateDarkOnContainer,
    secondary = CorporateDarkSecondary,
    onSecondary = CorporateDarkOnSecondary,
    secondaryContainer = CorporateDarkSecondaryContainer,
    onSecondaryContainer = CorporateDarkOnSecondaryContainer,
    tertiary = CorporateDarkTertiary,
    onTertiary = CorporateDarkOnTertiary,
    tertiaryContainer = CorporateDarkTertiaryContainer,
    onTertiaryContainer = CorporateDarkOnTertiaryContainer,
    background = BackgroundDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark
)

private val LightColorScheme = lightColorScheme(
    primary = CorporatePrimary,
    onPrimary = CorporateOnPrimary,
    primaryContainer = CorporatePrimaryContainer,
    onPrimaryContainer = CorporateOnPrimaryContainer,
    secondary = CorporateSecondary,
    onSecondary = CorporateOnSecondary,
    secondaryContainer = CorporateSecondaryContainer,
    onSecondaryContainer = CorporateOnSecondaryContainer,
    tertiary = CorporateTertiary,
    onTertiary = CorporateOnTertiary,
    tertiaryContainer = CorporateTertiaryContainer,
    onTertiaryContainer = CorporateOnTertiaryContainer,
    background = BackgroundLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun StaffManagementTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
