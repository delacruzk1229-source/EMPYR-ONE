package com.example.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// EMPYR ONE Prestige Black & Metallic Gold Palette
val EmpyrObsidian = Color(0xFF0B0B0B)        // Primary Background
val EmpyrCard = Color(0xFF171717)            // Primary Surface / Cards
val EmpyrCardElevated = Color(0xFF201F1C)    // Elevated Surface
val EmpyrCardSoft = Color(0xFF131210)        // Secondary subtle recessed container

val EmpyrGold = Color(0xFFC69A2B)            // Primary Metallic Gold Accent
val EmpyrGoldBright = Color(0xFFE5C158)      // Specular Gold Highlight
val EmpyrGoldDeep = Color(0xFF8F6B17)        // Antique Deep Gold
val EmpyrGoldMuted = Color(0xFF3D3219)       // Tinted gold border / subtle wash
val EmpyrGoldContainer = Color(0xFF261F10)   // Gold pill / active indicator background

val EmpyrWhite = Color(0xFFFFFFFF)           // Crisp primary text
val EmpyrIvory = Color(0xFFF3EFE6)           // Warm prestigious heading text
val EmpyrGraySecondary = Color(0xFFA3A098)   // Muted gray secondary text
val EmpyrGrayTertiary = Color(0xFF6E6B64)    // Subtle caption / hint text

val EmpyrDivider = Color(0xFF2A261E)         // Hairline obsidian-gold border
val EmpyrDividerStrong = Color(0xFF4A3C1E)   // Accent border for featured cards

// Semantic Status Tokens (Harmonized to Luxury Dark Palette)
val EmpyrSuccess = Color(0xFF4DA674)
val EmpyrSuccessBg = Color(0xFF13261C)
val EmpyrWarning = Color(0xFFD99B26)
val EmpyrWarningBg = Color(0xFF2A200E)
val EmpyrUrgent = Color(0xFFD45B5B)
val EmpyrUrgentBg = Color(0xFF2B1414)
val EmpyrInfo = Color(0xFF7CA0C6)
val EmpyrInfoBg = Color(0xFF141E2B)

val EmpyrGoldGradient = Brush.linearGradient(
    colors = listOf(EmpyrGoldDeep, EmpyrGold, EmpyrGoldBright, EmpyrGold)
)

val EmpyrGoldHorizontalBrush = Brush.horizontalGradient(
    colors = listOf(EmpyrGoldDeep, EmpyrGoldBright, EmpyrGold)
)

val EmpyrObsidianVignette = Brush.verticalGradient(
    colors = listOf(Color(0x000B0B0B), Color(0x990B0B0B), EmpyrObsidian)
)

val EmpyrHeroOverlay = Brush.horizontalGradient(
    colors = listOf(Color(0xEB0B0B0B), Color(0xB80B0B0B), Color(0x380B0B0B))
)

val EmpyrCardSheen = Brush.linearGradient(
    colors = listOf(Color(0x28E5C158), Color(0x00C69A2B), Color(0x14C69A2B))
)
