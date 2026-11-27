package com.example.expenseauto.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.CategoryKind
import com.example.expenseauto.ui.component.FlatCard
import com.example.expenseauto.ui.component.FlatIconTile
import com.example.expenseauto.ui.component.FlatTokens
import com.example.expenseauto.ui.component.categoryIcon
import com.example.expenseauto.ui.viewmodel.CategoriesUiState

@Composable
fun CategoriesScreen(
    uiState: CategoriesUiState,
    modifier: Modifier = Modifier
) {
    val expenseCount = uiState.categories.count { it.kind == CategoryKind.EXPENSE }
    val incomeCount = uiState.categories.count { it.kind == CategoryKind.INCOME }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = FlatTokens.ScreenHorizontalPadding, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(FlatTokens.ListGap)
    ) {
        // 1. Quiet Warm Paper Summary Card
        item {
            FlatCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FlatTokens.HeroPadding)
                ) {
                    Text(
                        text = "Categories & budgets",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${uiState.categories.size} active categories",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CategorySummaryBadge(
                            icon = Icons.AutoMirrored.Filled.TrendingUp,
                            label = "$expenseCount expense",
                            tint = MaterialTheme.colorScheme.error
                        )
                        CategorySummaryBadge(
                            icon = Icons.AutoMirrored.Filled.TrendingDown,
                            label = "$incomeCount income",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }
        }

        // 2. Section Title
        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "All categories",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // 3. Category Items
        items(uiState.categories, key = { it.id }) { cat ->
            CategoryCardItem(category = cat)
        }

        item {
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun CategorySummaryBadge(
    icon: ImageVector,
    label: String,
    tint: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(FlatTokens.ControlRadius))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(FlatTokens.ControlRadius)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = tint
        )
    }
}

@Composable
fun CategoryCardItem(category: Category) {
    val isIncome = category.kind == CategoryKind.INCOME
    val labelColor = if (isIncome) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
    val glyph = categoryIcon(category, isIncome)

    FlatCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FlatTokens.CardPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlatIconTile(
                icon = glyph,
                contentDescription = category.name,
                size = FlatTokens.TileSize,
                iconSize = 20.dp
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (category.isDefault) "Default category" else "Custom category",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(FlatTokens.ControlRadius)
                    )
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (isIncome) "Income" else "Expense",
                    style = MaterialTheme.typography.labelSmall,
                    color = labelColor
                )
            }
        }
    }
}
