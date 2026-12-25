package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// EMPYR CONNECT Luxury Palette: Deep Black, Metallic Gold & Dark Silver
val EmpyrObsidian = Color(0xFF080808)        // Deep Black (primary background)
val EmpyrRichBlack = Color(0xFF101010)       // Rich Black (recessed surface)
val EmpyrCardSoft = Color(0xFF101010)        // Secondary recessed container
val EmpyrCard = Color(0xFF191919)            // Charcoal (primary elevated cards)
val EmpyrCardElevated = Color(0xFF222222)    // Elevated Surface

val EmpyrGold = Color(0xFFC69A2B)            // Metallic Gold
val EmpyrGoldBright = Color(0xFFE6C875)      // Champagne Gold
val EmpyrGoldSpecular = Color(0xFFFFF3CC)    // Specular metallic glint
val EmpyrGoldDeep = Color(0xFF8A6516)        // Antique Deep Gold
val EmpyrGoldShadow = Color(0xFF4F3809)      // Bevel underside shadow gold
val EmpyrGoldMuted = Color(0xFF3A2F16)       // Tinted gold border / wash
val EmpyrGoldContainer = Color(0xFF241D0E)   // Gold pill / active nav background

val EmpyrSilverDark = Color(0xFF777777)      // Dark Silver
val EmpyrSilverLight = Color(0xFFC5C5C5)     // Light Silver / Chrome highlight
val EmpyrSilverBevel = Color(0xFF3B3B3B)     // Brushed metallic dark bevel

val EmpyrWhite = Color(0xFFFFFFFF)           // Pure White primary text
val EmpyrIvory = Color(0xFFF4F1EA)           // Warm prestigious heading text
val EmpyrGraySecondary = Color(0xFFA5A5A5)   // Secondary Gray
val EmpyrGrayTertiary = Color(0xFF777777)    // Dark Silver / captions

val EmpyrDivider = Color(0xFF2C2C2C)         // Subtle dark silver hairline border
val EmpyrDividerStrong = Color(0xFF524423)   // Gold-silver featured border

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
    colors = listOf(EmpyrCardElevated, EmpyrCard, Color(0xFF131313))
)

val EmpyrGoldHorizontalBrush = Brush.horizontalGradient(
    colors = listOf(EmpyrGoldDeep, EmpyrGoldBright, EmpyrGold)
)

val EmpyrObsidianVignette = Brush.verticalGradient(
    colors = listOf(Color(0x00080808), Color(0x99080808), EmpyrObsidian)
)

val EmpyrHeroOverlay = Brush.horizontalGradient(
    colors = listOf(Color(0xF0080808), Color(0xC2080808), Color(0x3D080808))
)

val EmpyrCardSheen = Brush.linearGradient(
    colors = listOf(Color(0x28E6C875), Color(0x00C69A2B), Color(0x18C5C5C5))
)
