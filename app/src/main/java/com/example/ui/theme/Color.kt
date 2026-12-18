package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// =============================================================================
// SPRINTCIRCLE DESIGN SYSTEM — CORE PALETTE
// Deep Plum / Charcoal Dark Theme + Warm Alabaster Light Theme
// =============================================================================

// Dark Theme Surface Hierarchy (Exact Spec)
val PlumBgPrimary = Color(0xFF100D16)       // Primary background
val PlumBgSecondary = Color(0xFF17131E)     // Secondary background / nav surface
val PlumSurface = Color(0xFF211A29)         // Elevated surface
val PlumSurfaceVariant = Color(0xFF2B2233)  // Elevated surface variant / interactive fills
val PlumDivider = Color(0xFF382E40)         // Subtle 1dp hairline divider
val PlumTextPrimary = Color(0xFFF6F1F7)     // Primary text
val PlumTextSecondary = Color(0xFFA99DAD)   // Secondary text / metadata

// Brand & Semantic Accents (Dark)
val SprintPink = Color(0xFFFF3478)          // Primary accent
val SprintCoral = Color(0xFFE84A52)         // Secondary accent
val SprintEmerald = Color(0xFF32C99A)       // Success
val SprintAmber = Color(0xFFF2B75D)         // Warning
val SprintDanger = Color(0xFFFF5C6C)        // Destructive / Overdue

// Light Theme Surface Hierarchy (Complementary Warm Off-White — Not Inverted)
val WarmLightBgPrimary = Color(0xFFFAF8F9)       // Warm alabaster background
val WarmLightBgSecondary = Color(0xFFF3EEF2)     // Subtle secondary surface / nav bar
val WarmLightSurface = Color(0xFFFFFFFF)         // Clean white elevated surface
val WarmLightSurfaceVariant = Color(0xFFF3ECF1)  // Subtle muted surface fill
val WarmLightDivider = Color(0xFFE6DCE6)         // Hairline separator
val WarmLightTextPrimary = Color(0xFF18121E)     // Crisp deep plum-charcoal ink
val WarmLightTextSecondary = Color(0xFF6B5E73)   // Readable muted metadata

// Brand & Semantic Accents (Light — restrained, accessible contrast)
val LightSprintPink = Color(0xFFE02064)
val LightSprintCoral = Color(0xFFD63844)
val LightSprintEmerald = Color(0xFF159A70)
val LightSprintAmber = Color(0xFFC4821D)
val LightSprintDanger = Color(0xFFD92D42)

// Legacy aliases preserved for compatibility across modules
val HotPink = SprintPink
val ElectricCrimson = SprintCoral
val NeonCoralRed = SprintCoral
val SoftRosePink = Color(0xFFFF6BA3)
val BerryMagenta = Color(0xFF9C1B4E)
val DeepRuby = Color(0xFF7D1838)
val StreakGold = SprintAmber
val SuccessMint = SprintEmerald
val WarningAmber = SprintAmber
val DangerRed = LightSprintDanger

// Avatar Color Palette for Onboarding & Profiles (stored as hex string in Firestore)
val AvatarColorHexOptions = listOf(
    "#FF3478", // Sprint Pink
    "#E84A52", // Coral Red
    "#32C99A", // Emerald Mint
    "#F2B75D", // Warm Amber
    "#9D6BFF", // Soft Violet
    "#38BDF8", // Sky Cyan
    "#EC4899", // Rose
    "#FB7185"  // Flamingo
)

val AvatarPaletteHex: List<String> = AvatarColorHexOptions
