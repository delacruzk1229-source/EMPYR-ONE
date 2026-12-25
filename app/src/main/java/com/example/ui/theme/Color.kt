package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// EMPYR CONNECT Luxury Palette: Deep Black, Metallic Gold & Dark Silver
val EmpyrObsidian = Color(0xFF050505)        // Deep Black (primary background)
val EmpyrRichBlack = Color(0xFF171717)       // Rich Black (recessed surface)
val EmpyrCardSoft = Color(0xFF171717)        // Secondary recessed container
val EmpyrCard = Color(0xFF171717)            // Charcoal (primary elevated cards)
val EmpyrCardElevated = Color(0xFF222222)    // Elevated Surface

val EmpyrGold = Color(0xFFD6B45C)            // Metallic Gold
val EmpyrGoldBright = Color(0xFFF5DEA0)      // Champagne Gold
val EmpyrGoldSpecular = Color(0xFFFFF4D1)    // Specular metallic glint
val EmpyrGoldDeep = Color(0xFF987126)        // Antique Deep Gold
val EmpyrGoldShadow = Color(0xFF4F3809)      // Bevel underside shadow gold
val EmpyrGoldMuted = Color(0xFF80652E)       // Tinted gold border / wash
val EmpyrGoldContainer = Color(0xFF2A2110)   // Gold pill / active nav background

val EmpyrSilverDark = Color(0xFF777777)      // Dark Silver
val EmpyrSilverLight = Color(0xFFA6A6A6)     // Light Silver / Chrome highlight
val EmpyrSilverBevel = Color(0xFF3B3B3B)     // Brushed metallic dark bevel

val EmpyrWhite = Color(0xFFFFFFFF)           // Pure White primary text
val EmpyrIvory = Color(0xFFF5F0E5)           // Warm prestigious heading text
val EmpyrGraySecondary = Color(0xFFA6A6A6)   // Secondary Gray
val EmpyrGrayTertiary = Color(0xFF777777)    // Dark Silver / captions

val EmpyrDivider = Color(0xFF80652E)         // Subtle dark silver hairline border
val EmpyrDividerStrong = Color(0xFF80652E)   // Gold-silver featured border

// Semantic Status Tokens (Harmonized to Luxury Dark Palette)
val EmpyrSuccess = Color(0xFF4DA674)
val EmpyrSuccessBg = Color(0xFF11241A)
val EmpyrWarning = Color(0xFFD99B26)
val EmpyrWarningBg = Color(0xFF261C0B)
val EmpyrUrgent = Color(0xFFD45B5B)
val EmpyrUrgentBg = Color(0xFF281212)
val EmpyrInfo = Color(0xFF7CA0C6)
val EmpyrInfoBg = Color(0xFF121C29)

val EmpyrGoldGradient = Brush.linearGradient(
    colors = listOf(EmpyrGoldDeep, EmpyrGold, EmpyrGoldBright, EmpyrGold)
)

val EmpyrGoldBevelGradient = Brush.verticalGradient(
    colors = listOf(EmpyrGoldBright, EmpyrGold, Color(0xFFA37B1C))
)

val EmpyrSilverBevelGradient = Brush.linearGradient(
    colors = listOf(EmpyrSilverLight.copy(alpha = 0.65f), EmpyrSilverDark.copy(alpha = 0.5f), EmpyrSilverBevel)
)

val EmpyrMetallicSurfaceGradient = Brush.verticalGradient(
    colors = listOf(EmpyrCardElevated, EmpyrCard, Color(0xFF111111))
)

val EmpyrGoldHorizontalBrush = Brush.horizontalGradient(
    colors = listOf(EmpyrGoldDeep, EmpyrGoldBright, EmpyrGold)
)

val EmpyrObsidianVignette = Brush.verticalGradient(
    colors = listOf(Color(0x00050505), Color(0x99050505), EmpyrObsidian)
)

val EmpyrHeroOverlay = Brush.horizontalGradient(
    colors = listOf(Color(0xF0050505), Color(0xC2050505), Color(0x3D050505))
)

val EmpyrCardSheen = Brush.linearGradient(
    colors = listOf(Color(0x28E6C875), Color(0x00C69A2B), Color(0x18C5C5C5))
)
