package com.example.expenseauto.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    SYSTEM,
    DYNAMIC,
    LIGHT,
    DARK
}

private val WarmDarkColorScheme = darkColorScheme(
    primary = MossAccentDark,
    onPrimary = WarmBgDark,
    primaryContainer = MossAccentSubtleDark,
    onPrimaryContainer = WarmTextPrimaryDark,
    secondary = SemanticIncomeDark,
    onSecondary = WarmBgDark,
    secondaryContainer = WarmRaisedDark,
    onSecondaryContainer = WarmTextPrimaryDark,
    tertiary = WarmTextSecondaryDark,
    onTertiary = WarmBgDark,
    tertiaryContainer = WarmRaisedDark,
    onTertiaryContainer = WarmTextPrimaryDark,
    error = SemanticExpenseDark,
    onError = WarmBgDark,
    errorContainer = WarmRaisedDark,
    onErrorContainer = WarmTextPrimaryDark,
    background = WarmBgDark,
    onBackground = WarmTextPrimaryDark,
    surface = WarmSurfaceDark,
    onSurface = WarmTextPrimaryDark,
    surfaceVariant = WarmRaisedDark,
    onSurfaceVariant = WarmTextSecondaryDark,
    outline = WarmBorderStrongDark,
    outlineVariant = WarmBorderDark
)

private val WarmLightColorScheme = lightColorScheme(
    primary = MossAccentLight,
    onPrimary = Color.White,
    primaryContainer = MossAccentSubtleLight,
    onPrimaryContainer = WarmTextPrimaryLight,
    secondary = SemanticIncomeLight,
    onSecondary = Color.White,
    secondaryContainer = WarmRaisedLight,
    onSecondaryContainer = WarmTextPrimaryLight,
    tertiary = WarmTextSecondaryLight,
    onTertiary = Color.White,
    tertiaryContainer = WarmRaisedLight,
    onTertiaryContainer = WarmTextPrimaryLight,
    error = SemanticExpenseLight,
    onError = Color.White,
    errorContainer = WarmRaisedLight,
    onErrorContainer = WarmTextPrimaryLight,
    background = WarmBgLight,
    onBackground = WarmTextPrimaryLight,
    surface = WarmSurfaceLight,
    onSurface = WarmTextPrimaryLight,
    surfaceVariant = WarmRaisedLight,
    onSurfaceVariant = WarmTextSecondaryLight,
    outline = WarmBorderStrongLight,
    outlineVariant = WarmBorderLight
)

@Composable
fun ExpenseAutoTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val isSystemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemDark
        ThemeMode.DYNAMIC -> false
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) WarmDarkColorScheme else WarmLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
