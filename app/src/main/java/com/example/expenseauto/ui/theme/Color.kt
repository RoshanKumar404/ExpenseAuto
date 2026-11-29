package com.example.expenseauto.ui.theme

import androidx.compose.ui.graphics.Color

// =========================================================================
// Warm Paper & 8-Color Accent Palette (WCAG AA in Light & Dark modes)
// =========================================================================

// Light Warm Paper Neutrals
val WarmBgLight = Color(0xFFF7F4EE)
val WarmSurfaceLight = Color(0xFFFDFBF7)
val WarmRaisedLight = Color(0xFFEFE9DF)
val WarmBorderLight = Color(0xFFE2DBD0)
val WarmBorderStrongLight = Color(0xFFD2C9BA)
val WarmTextPrimaryLight = Color(0xFF1F1B16)
val WarmTextSecondaryLight = Color(0xFF5E554A)
val WarmTextMutedLight = Color(0xFF7B7266)

// Dark Warm Neutrals
val WarmBgDark = Color(0xFF161513)
val WarmSurfaceDark = Color(0xFF1C1A18)
val WarmRaisedDark = Color(0xFF262421)
val WarmBorderDark = Color(0xFF2E2A26)
val WarmBorderStrongDark = Color(0xFF3E3933)
val WarmTextPrimaryDark = Color(0xFFEFE9DE)
val WarmTextSecondaryDark = Color(0xFFAAA398)
val WarmTextMutedDark = Color(0xFF8A847A)

// Semantic Colors (income, expense, warnings)
val SemanticIncomeLight = Color(0xFF15803D)  // 4.96:1 on #FDFBF7
val SemanticExpenseLight = Color(0xFFDC2626) // 4.68:1 on #FDFBF7
val SemanticIncomeDark = Color(0xFF4CC38A)
val SemanticExpenseDark = Color(0xFFE5484D)

val WarningContainerLight = Color(0xFFFEF3C7)
val WarningBorderLight = Color(0xFFF59E0B)
val WarningTextLight = Color(0xFF78350F)

// Default accent references (also used by Splash mark)
val MossAccentLight = Color(0xFF2E5831)
val MossAccentDark = Color(0xFF81C784)

/**
 * 8-color accent palette synchronized across both Light and Dark themes.
 */
enum class AppAccentColor(
    val displayName: String,
    val lightPrimary: Color,
    val lightContainer: Color,
    val darkPrimary: Color,
    val darkContainer: Color
) {
    MOSS(
        displayName = "Moss",
        lightPrimary = Color(0xFF2E5831),
        lightContainer = Color(0xFFE7EFE8),
        darkPrimary = Color(0xFF81C784),
        darkContainer = Color(0xFF203022)
    ),
    COBALT(
        displayName = "Cobalt",
        lightPrimary = Color(0xFF1976D2),
        lightContainer = Color(0xFFE3F2FD),
        darkPrimary = Color(0xFF64B5F6),
        darkContainer = Color(0xFF1A2938)
    ),
    TEAL(
        displayName = "Teal",
        lightPrimary = Color(0xFF00796B),
        lightContainer = Color(0xFFE0F2F1),
        darkPrimary = Color(0xFF4DB6AC),
        darkContainer = Color(0xFF172D2B)
    ),
    INDIGO(
        displayName = "Indigo",
        lightPrimary = Color(0xFF3949AB),
        lightContainer = Color(0xFFE8EAF6),
        darkPrimary = Color(0xFF7986CB),
        darkContainer = Color(0xFF1E2238)
    ),
    PLUM(
        displayName = "Plum",
        lightPrimary = Color(0xFF7B1FA2),
        lightContainer = Color(0xFFF3E5F5),
        darkPrimary = Color(0xFFCE93D8),
        darkContainer = Color(0xFF2E1E33)
    ),
    TERRACOTTA(
        displayName = "Terracotta",
        lightPrimary = Color(0xFFBF360C),
        lightContainer = Color(0xFFFBE9E7),
        darkPrimary = Color(0xFFFF8A65),
        darkContainer = Color(0xFF36211B)
    ),
    CRIMSON(
        displayName = "Crimson",
        lightPrimary = Color(0xFFB91C1C),
        lightContainer = Color(0xFFFEE2E2),
        darkPrimary = Color(0xFFF87171),
        darkContainer = Color(0xFF351D1D)
    ),
    OCHRE(
        displayName = "Ochre",
        lightPrimary = Color(0xFF92400E),
        lightContainer = Color(0xFFFEF3C7),
        darkPrimary = Color(0xFFFBBF24),
        darkContainer = Color(0xFF332818)
    )
}
