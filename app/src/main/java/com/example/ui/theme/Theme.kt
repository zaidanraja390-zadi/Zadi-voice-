package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ZadiDarkColorScheme = darkColorScheme(
    primary = ZadiCyan,
    onPrimary = ZadiVoidBlack,
    primaryContainer = ZadiSurfaceElevated,
    onPrimaryContainer = ZadiTextPrimaryDark,
    secondary = ZadiViolet,
    onSecondary = ZadiTextPrimaryDark,
    secondaryContainer = ZadiDeepNavy,
    onSecondaryContainer = ZadiCyan,
    tertiary = ZadiElectricBlue,
    onTertiary = ZadiTextPrimaryDark,
    background = ZadiVoidBlack,
    onBackground = ZadiTextPrimaryDark,
    surface = ZadiDeepNavy,
    onSurface = ZadiTextPrimaryDark,
    surfaceVariant = ZadiSurfaceNavy,
    onSurfaceVariant = ZadiTextSecondaryDark,
    outline = ZadiBorderGlow,
    error = ZadiDanger,
    onError = ZadiTextPrimaryDark
)

private val ZadiLightColorScheme = lightColorScheme(
    primary = ZadiLightPrimary,
    onPrimary = ZadiLightSurface,
    primaryContainer = ZadiLightSurfaceVariant,
    onPrimaryContainer = ZadiTextPrimaryLight,
    secondary = ZadiLightSecondary,
    onSecondary = ZadiLightSurface,
    secondaryContainer = ZadiLightSurfaceVariant,
    onSecondaryContainer = ZadiTextPrimaryLight,
    tertiary = ZadiLightTertiary,
    onTertiary = ZadiLightSurface,
    background = ZadiLightBackground,
    onBackground = ZadiTextPrimaryLight,
    surface = ZadiLightSurface,
    onSurface = ZadiTextPrimaryLight,
    surfaceVariant = ZadiLightSurfaceVariant,
    onSurfaceVariant = ZadiTextSecondaryLight,
    outline = ZadiLightBorder,
    error = ZadiDanger,
    onError = ZadiLightSurface
)

val ZadiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ZadiVoiceTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ZadiDarkColorScheme else ZadiLightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = ZadiTypography,
        shapes = ZadiShapes,
        content = content
    )
}
