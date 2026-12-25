package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ColorElevatedHighest = Color(0xFF2B2B2B)

private val EmpyrDarkColorScheme = darkColorScheme(
    primary = EmpyrGold,
    onPrimary = EmpyrObsidian,
    primaryContainer = EmpyrGoldContainer,
    onPrimaryContainer = EmpyrGoldBright,
    secondary = EmpyrSilverLight,
    onSecondary = EmpyrObsidian,
    secondaryContainer = EmpyrCardElevated,
    onSecondaryContainer = EmpyrIvory,
    tertiary = EmpyrGoldBright,
    onTertiary = EmpyrObsidian,
    background = EmpyrObsidian,
    onBackground = EmpyrWhite,
    surface = EmpyrCard,
    onSurface = EmpyrWhite,
    surfaceVariant = EmpyrCardElevated,
    onSurfaceVariant = EmpyrGraySecondary,
    surfaceContainerLowest = EmpyrObsidian,
    surfaceContainerLow = EmpyrRichBlack,
    surfaceContainer = EmpyrCard,
    surfaceContainerHigh = EmpyrCardElevated,
    surfaceContainerHighest = ColorElevatedHighest,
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
