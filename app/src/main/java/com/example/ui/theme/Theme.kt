package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorElevatedSurface = androidx.compose.ui.graphics.Color(0xFF282520)

private val EmpyrDarkColorScheme = darkColorScheme(
    primary = EmpyrGold,
    onPrimary = EmpyrObsidian,
    primaryContainer = EmpyrGoldContainer,
    onPrimaryContainer = EmpyrGoldBright,
    secondary = EmpyrGoldBright,
    onSecondary = EmpyrObsidian,
    secondaryContainer = EmpyrCardElevated,
    onSecondaryContainer = EmpyrIvory,
    tertiary = EmpyrGoldDeep,
    onTertiary = EmpyrWhite,
    background = EmpyrObsidian,
    onBackground = EmpyrWhite,
    surface = EmpyrCard,
    onSurface = EmpyrWhite,
    surfaceVariant = EmpyrCardElevated,
    onSurfaceVariant = EmpyrGraySecondary,
    surfaceContainerLowest = EmpyrObsidian,
    surfaceContainerLow = EmpyrCardSoft,
    surfaceContainer = EmpyrCard,
    surfaceContainerHigh = EmpyrCardElevated,
    surfaceContainerHighest = ColorElevatedSurface,
    outline = EmpyrDividerStrong,
    outlineVariant = EmpyrDivider,
    error = EmpyrUrgent,
    onError = EmpyrWhite,
    errorContainer = EmpyrUrgentBg,
    onErrorContainer = EmpyrUrgent
)

val EmpyrShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun EmpyrOneTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EmpyrDarkColorScheme,
        typography = EmpyrTypography,
        shapes = EmpyrShapes,
        content = content
    )
}
