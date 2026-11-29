package com.example.expenseauto.ui.component

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.Money
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
 * Observes real-time device internet connectivity via [ConnectivityManager].
 */
@Composable
fun rememberIsOnline(): Boolean {
    val context = LocalContext.current
    val cm = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    }

    fun checkConnected(): Boolean {
        val manager = cm ?: return false
        val activeNetwork = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    var isOnline by remember { mutableStateOf(checkConnected()) }

    DisposableEffect(cm) {
        if (cm == null) return@DisposableEffect onDispose {}
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = checkConnected()
            }

            override fun onLost(network: Network) {
                isOnline = checkConnected()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                isOnline = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
        onDispose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }

    return isOnline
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
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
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

/**
 * Shared transaction row used on the dedicated Transaction History screen.
 */
@Composable
fun TransactionRowItem(
    transaction: Transaction,
    category: Category?,
    onClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    val formatter = remember { SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()) }
    val formattedDate = formatter.format(Date(transaction.occurredAt))

    val isIncome = transaction.type == TransactionType.INCOME
    val amountColor = if (isIncome) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
    val amountPrefix = if (isIncome) "+ " else "- "
    val isCreditCard = transaction.accountId == AccountIds.CREDIT_CARD
    val glyph = if (isCreditCard) Icons.Default.CreditCard else categoryIcon(category, isIncome)
    val accountBadgeLabel = if (isCreditCard) "Credit Card" else "Bank"
    val directionLabel = when {
        isCreditCard && transaction.source == TransactionSource.CC_REPAYMENT -> "Repayment"
        isCreditCard -> "Card Spend"
        transaction.source == TransactionSource.CC_REPAYMENT -> "CC Bill"
        isIncome -> "Credit"
        else -> "Debit"
    }
    val modeLabel = transaction.paymentMode.label
    val balSnippet = transaction.reportedBalancePaise?.let { bal ->
        if (isCreditCard) "Avl ${Money.formatPaise(bal)}" else "Bal ${Money.formatPaise(bal)}"
    }
    val metaLine = listOfNotNull(
        category?.name ?: "General",
        directionLabel,
        modeLabel,
        balSnippet,
        formattedDate
    ).joinToString(" · ")

    FlatCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FlatTokens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlatIconTile(
                icon = glyph,
                contentDescription = category?.name ?: if (isIncome) "Income" else "Expense",
                size = FlatTokens.TileSize,
                iconSize = 20.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = transaction.title.ifBlank { transaction.merchant ?: "Transaction" },
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isCreditCard) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                            .border(
                                1.dp,
                                if (isCreditCard) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = accountBadgeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isCreditCard) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = "$amountPrefix${Money.formatPaise(transaction.amountPaise)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = amountColor
            )

            if (onDeleteClick != null) {
                Spacer(modifier = Modifier.width(4.dp))
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(FlatTokens.TouchTargetMin)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete transaction",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
