package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ColorElevatedHighest = Color(0xFF2B2B2B)

// Light Mode Palette — crisp warm ivory/white with deep charcoal text and refined antique gold
val EmpyrLightBg = Color(0xFFF6F4EF)
val EmpyrLightSurface = Color(0xFFFFFFFF)
val EmpyrLightSurfaceVariant = Color(0xFFECE8DF)
val EmpyrLightGold = Color(0xFF9A7214)
val EmpyrLightGoldContainer = Color(0xFFF3E9CC)
val EmpyrLightOnBg = Color(0xFF161616)
val EmpyrLightOnSurfaceVariant = Color(0xFF56534C)
val EmpyrLightOutline = Color(0xFFCBBFA0)
val EmpyrLightOutlineVariant = Color(0xFFE0DBD0)

val LocalEmpyrDarkTheme = compositionLocalOf { true }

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

private val EmpyrLightColorScheme = lightColorScheme(
    primary = EmpyrLightGold,
    onPrimary = Color.White,
    primaryContainer = EmpyrLightGoldContainer,
    onPrimaryContainer = Color(0xFF4A3400),
    secondary = Color(0xFF545149),
    onSecondary = Color.White,
    secondaryContainer = EmpyrLightSurfaceVariant,
    onSecondaryContainer = EmpyrLightOnBg,
    tertiary = EmpyrGold,
    onTertiary = Color.White,
    background = EmpyrLightBg,
    onBackground = EmpyrLightOnBg,
    surface = EmpyrLightSurface,
    onSurface = EmpyrLightOnBg,
    surfaceVariant = EmpyrLightSurfaceVariant,
    onSurfaceVariant = EmpyrLightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAF9F6),
    surfaceContainer = EmpyrLightSurface,
    surfaceContainerHigh = EmpyrLightSurfaceVariant,
    surfaceContainerHighest = Color(0xFFE3DDD1),
    outline = EmpyrLightOutline,
    outlineVariant = EmpyrLightOutlineVariant,
    error = Color(0xFFB33939),
    onError = Color.White,
    errorContainer = Color(0xFFFDEAEA),
    onErrorContainer = Color(0xFF7A1D1D)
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
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalEmpyrDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) EmpyrDarkColorScheme else EmpyrLightColorScheme,
            typography = EmpyrTypography,
            shapes = EmpyrShapes,
            content = content
        )
    }
}


/**
 * Theme-aware semantic text colors for screens that previously used fixed dark-palette tokens.
 * Gold remains recognizably gold in Light Mode; ivory/white text becomes charcoal.
 */
@Composable
fun empyrGoldTextColor(): Color =
    if (LocalEmpyrDarkTheme.current) EmpyrGoldBright else EmpyrLightGold

@Composable
fun empyrPrimaryTextColor(): Color =
    if (LocalEmpyrDarkTheme.current) EmpyrWhite else EmpyrLightOnBg

@Composable
fun empyrSecondaryTextColor(): Color =
    if (LocalEmpyrDarkTheme.current) EmpyrGraySecondary else EmpyrLightOnSurfaceVariant

@Composable
fun empyrIvoryTextColor(): Color =
    if (LocalEmpyrDarkTheme.current) EmpyrIvory else EmpyrLightOnBg


@Composable
fun empyrBaseGoldTextColor(): Color =
    if (LocalEmpyrDarkTheme.current) EmpyrGold else EmpyrLightGold
