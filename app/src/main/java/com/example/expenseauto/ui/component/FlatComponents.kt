package com.example.expenseauto.ui.component

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.expenseauto.core.model.Category

/** Shared spacing and radius tokens on a 4dp grid. */
object FlatTokens {
    val CardRadius = 8.dp
    val TileRadius = 8.dp
    val ControlRadius = 6.dp
    val CardPadding = 16.dp
    val HeroPadding = 20.dp
    val ScreenHorizontalPadding = 16.dp
    val SectionGap = 16.dp
    val ListGap = 12.dp
    val TouchTargetMin = 48.dp
    val TileSize = 44.dp
    val CompactTileSize = 40.dp
    val ButtonHeight = 40.dp
}

/**
 * Returns true when system animations are disabled (prefers-reduced-motion equivalent on Android).
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        val scale = runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
        }.getOrDefault(1f)
        scale == 0f
    }
}

/** Zero-elevation button helper. */
@Composable
fun flatButtonElevation() = ButtonDefaults.buttonElevation(
    defaultElevation = 0.dp,
    pressedElevation = 0.dp,
    focusedElevation = 0.dp,
    hoveredElevation = 0.dp,
    disabledElevation = 0.dp
)

/**
 * Quiet 2D ledger card: warm paper surface, crisp 1dp hairline border, zero shadows.
 */
@Composable
fun FlatCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val clickableModifier = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(FlatTokens.CardRadius))
            .clickable(role = Role.Button, onClick = onClick)
    } else {
        modifier
    }

    Card(
        modifier = clickableModifier,
        shape = RoundedCornerShape(FlatTokens.CardRadius),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        content()
    }
}

/**
 * Quiet monochrome icon container following unslop: icons adopt the neutral surface/text role.
 */
@Composable
fun FlatIconTile(
    icon: ImageVector,
    contentDescription: String?,
    backgroundColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    iconTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    size: Dp = FlatTokens.TileSize,
    iconSize: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(FlatTokens.TileRadius))
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Quiet segmented control with hairline border and a single accent fill on the selected tab.
 */
@Composable
fun <T> FlatSegmentedControl(
    options: List<T>,
    selectedOption: T,
    onOptionSelected: (T) -> Unit,
    labelProvider: (T) -> String,
    activeColorProvider: @Composable (T) -> Color = { MaterialTheme.colorScheme.primary },
    activeTextColorProvider: @Composable (T) -> Color = { MaterialTheme.colorScheme.onPrimary },
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FlatTokens.ControlRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(FlatTokens.ControlRadius))
            .padding(4.dp)
    ) {
        options.forEach { option ->
            val isSelected = option == selectedOption
            val activeBg = activeColorProvider(option)
            val textColor = if (isSelected) {
                activeTextColorProvider(option)
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 38.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isSelected) activeBg else Color.Transparent)
                    .clickable(role = Role.Tab) { onOptionSelected(option) }
                    .padding(PaddingValues(horizontal = 8.dp, vertical = 8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelProvider(option),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Maps a category to a single vector glyph without rainbow tile colors.
 */
fun categoryIcon(category: Category?, isIncome: Boolean): ImageVector {
    val name = category?.name.orEmpty()
    return when {
        category?.icon == "coins" || isIncome -> Icons.Default.AccountBalanceWallet
        name.contains("Food", ignoreCase = true) -> Icons.Default.Fastfood
        name.contains("Travel", ignoreCase = true) || name.contains("Transport", ignoreCase = true) -> Icons.Default.DirectionsCar
        name.contains("Shop", ignoreCase = true) -> Icons.Default.ShoppingBag
        name.contains("Bill", ignoreCase = true) -> Icons.Default.Receipt
        name.isNotBlank() -> Icons.AutoMirrored.Filled.Label
        else -> Icons.Default.CreditCard
    }
}
