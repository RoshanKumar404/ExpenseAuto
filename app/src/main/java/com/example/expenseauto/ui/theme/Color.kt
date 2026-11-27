package com.example.expenseauto.ui.theme

import androidx.compose.ui.graphics.Color

// =========================================================================
// Warm Paper & Moss Palette (unslop tokens)
// =========================================================================

// Light Warm Paper Neutrals
val WarmBgLight = Color(0xFFF7F4EE)          // Page canvas
val WarmSurfaceLight = Color(0xFFFDFBF7)     // Card & bar surface
val WarmRaisedLight = Color(0xFFEFE9DF)      // Inset box, secondary button, icon box
val WarmBorderLight = Color(0xFFE2DBD0)      // Quiet hairline border
val WarmBorderStrongLight = Color(0xFFD2C9BA)
val WarmTextPrimaryLight = Color(0xFF1F1B16) // Ink primary text (14.4:1 on card)
val WarmTextSecondaryLight = Color(0xFF5E554A) // Secondary text (6.5:1 on card)
val WarmTextMutedLight = Color(0xFF7B7266)   // Muted meta & icons (4.65:1 on card)

// Dark Warm Neutrals
val WarmBgDark = Color(0xFF161513)           // Page canvas
val WarmSurfaceDark = Color(0xFF1C1A18)      // Card & bar surface
val WarmRaisedDark = Color(0xFF262421)       // Inset box, secondary button, icon box
val WarmBorderDark = Color(0xFF2E2A26)       // Quiet hairline border
val WarmBorderStrongDark = Color(0xFF3E3933)
val WarmTextPrimaryDark = Color(0xFFEFE9DE)  // Primary text
val WarmTextSecondaryDark = Color(0xFFAAA398) // Secondary text
val WarmTextMutedDark = Color(0xFF8A847A)    // Muted meta & icons

// Single Brand Accent (Moss Green)
val MossAccentLight = Color(0xFF2E5831)      // 8.1:1 with white text
val MossAccentSubtleLight = Color(0xFFE7EFE8)
val MossAccentDark = Color(0xFF81C784)       // High-contrast sage on dark surfaces
val MossAccentSubtleDark = Color(0xFF203022)

// Semantic Colors (reserved strictly for income/expense figures, chart series, and alerts)
val SemanticIncomeLight = Color(0xFF15803D)  // 4.96:1 on #FDFBF7
val SemanticExpenseLight = Color(0xFFDC2626) // 4.68:1 on #FDFBF7
val SemanticIncomeDark = Color(0xFF4CC38A)
val SemanticExpenseDark = Color(0xFFE5484D)

val WarningContainerLight = Color(0xFFFEF3C7)
val WarningBorderLight = Color(0xFFF59E0B)
val WarningTextLight = Color(0xFF78350F)

// Semantic Compatibility Aliases
val FlatOrangeDark = SemanticExpenseLight
val FlatBlueDark = MossAccentLight
val FlatGreenDark = SemanticIncomeLight
val FlatCyanDark = MossAccentLight
val FlatAmber = WarningBorderLight
val FlatBorder = WarmRaisedLight
val FlatText = WarmTextPrimaryLight
val SagePrimary = MossAccentLight
