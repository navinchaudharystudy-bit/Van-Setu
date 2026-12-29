package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = ForestDeep,
    onPrimary = PureWhite,
    primaryContainer = ForestMid,
    onPrimaryContainer = BrassLight,
    secondary = RoyalGold,
    onSecondary = ForestDeep,
    secondaryContainer = BrassLight,
    onSecondaryContainer = ForestDeep,
    tertiary = StatusGreen,
    onTertiary = PureWhite,
    background = CreamCanvas,
    onBackground = ForestInk,
    surface = CreamSoft,
    onSurface = ForestInk,
    surfaceVariant = ForestSurfaceContainer,
    onSurfaceVariant = ForestMutedInk,
    outline = RoyalGold,
    outlineVariant = ForestDeep.copy(alpha = 0.25f),
    error = SosRed,
    onError = PureWhite
)

private val NightPatrolDarkScheme = darkColorScheme(
    primary = NightPrimary,
    onPrimary = NightBg,
    primaryContainer = NightSurfaceElevated,
    onPrimaryContainer = NightPrimary,
    secondary = NightSecondary,
    onSecondary = NightBg,
    secondaryContainer = ForestDeep,
    onSecondaryContainer = BrassLight,
    tertiary = NightPrimary,
    onTertiary = NightBg,
    background = NightBg,
    onBackground = NightInk,
    surface = NightSurface,
    onSurface = NightInk,
    surfaceVariant = NightSurfaceElevated,
    onSurfaceVariant = NightMutedInk,
    outline = NightSecondary,
    outlineVariant = NightPrimary.copy(alpha = 0.30f),
    error = SosRedBright,
    onError = PureWhite
)

val VanSetuShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun VanSetuTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) NightPatrolDarkScheme else LightColorScheme,
        typography = VanSetuTypography,
        shapes = VanSetuShapes,
        content = content
    )
}
