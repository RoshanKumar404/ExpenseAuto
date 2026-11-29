package com.example.expenseauto.ui.screen

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.CategoryKind
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.ui.component.FlatSegmentedControl
import com.example.expenseauto.ui.component.FlatTokens
import com.example.expenseauto.ui.component.categoryIcon
import com.example.expenseauto.ui.component.flatButtonElevation
import com.example.expenseauto.ui.component.rememberReducedMotion

@Composable
fun AddEditTransactionDialog(
    categories: List<Category>,
    initialAccountId: String = AccountIds.PRIMARY_BANK,
    onDismiss: () -> Unit,
    onConfirm: (
        title: String,
        amountText: String,
        type: TransactionType,
        categoryId: String,
        accountId: String,
        source: TransactionSource
    ) -> Unit,
    onCreateCategory: ((name: String, kind: CategoryKind) -> String)? = null
) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var selectedAccountId by remember(initialAccountId) { mutableStateOf(initialAccountId) }
    val isCreditCard = selectedAccountId == AccountIds.CREDIT_CARD
    val currentType = if (selectedTabIndex == 0) TransactionType.EXPENSE else TransactionType.INCOME
    val targetKind = if (selectedTabIndex == 0) CategoryKind.EXPENSE else CategoryKind.INCOME

    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }

    val dynamicCategories = remember(categories, targetKind) {
        categories.filter { it.kind == targetKind }
    }

    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var showNewCategoryInput by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }

    LaunchedEffect(targetKind, dynamicCategories) {
        if (selectedCategory?.kind != targetKind) {
            selectedCategory = dynamicCategories.firstOrNull()
        }
    }

    val reducedMotion = rememberReducedMotion()
    val activeColor by animateColorAsState(
        targetValue = if (selectedTabIndex == 0) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.secondary
        },
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 150),
        label = "activeColor"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(FlatTokens.CardRadius),
        tonalElevation = 0.dp,
        title = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add transaction",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(FlatTokens.TouchTargetMin)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(FlatTokens.ControlRadius)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close dialog",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                FlatSegmentedControl(
                    options = listOf(AccountIds.PRIMARY_BANK, AccountIds.CREDIT_CARD),
                    selectedOption = selectedAccountId,
                    onOptionSelected = { selectedAccountId = it },
                    labelProvider = { acctId ->
                        if (acctId == AccountIds.CREDIT_CARD) "Credit Card" else "Bank / Debit"
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                FlatSegmentedControl(
                    options = listOf(TransactionType.EXPENSE, TransactionType.INCOME),
                    selectedOption = currentType,
                    onOptionSelected = { type ->
                        selectedTabIndex = if (type == TransactionType.EXPENSE) 0 else 1
                        showNewCategoryInput = false
                    },
                    labelProvider = { type ->
                        if (isCreditCard) {
                            if (type == TransactionType.EXPENSE) "Card Spend" else "Repayment"
                        } else {
                            if (type == TransactionType.EXPENSE) "Expense" else "Income"
                        }
                    },
                    activeColorProvider = { type ->
                        if (type == TransactionType.EXPENSE) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }
                    },
                    activeTextColorProvider = { type ->
                        if (type == TransactionType.EXPENSE) {
                            MaterialTheme.colorScheme.onError
                        } else {
                            MaterialTheme.colorScheme.onSecondary
                        }
                    }
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amountText = input
                        }
                    },
                    label = { Text("Amount") },
                    placeholder = { Text("0.00") },
                    leadingIcon = {
                        Text(
                            text = "₹",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = activeColor,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = activeColor,
                        focusedLabelColor = activeColor
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(if (selectedTabIndex == 0) "Merchant / Title" else "Source / Title")
                    },
                    placeholder = {
                        Text(
                            if (selectedTabIndex == 0) {
                                "Swiggy, Groceries, Amazon"
                            } else {
                                "Salary, Client Payout, Dividend"
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    modifier = Modifier.fillMaxWidth()
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Choose category",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(dynamicCategories, key = { it.id }) { cat ->
                            val isSelected = selectedCategory?.id == cat.id
                            val glyph = categoryIcon(cat, cat.kind == CategoryKind.INCOME)
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = RoundedCornerShape(FlatTokens.ControlRadius)
                                    )
                                    .clickable(role = Role.RadioButton) { selectedCategory = cat }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = glyph,
                                    contentDescription = null,
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }

                        if (onCreateCategory != null) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(FlatTokens.ControlRadius)
                                        )
                                        .clickable(role = Role.Button) { showNewCategoryInput = !showNewCategoryInput }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "New",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    if (showNewCategoryInput && onCreateCategory != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = newCategoryName,
                                onValueChange = { newCategoryName = it },
                                label = { Text("New category name") },
                                singleLine = true,
                                shape = RoundedCornerShape(FlatTokens.ControlRadius),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    if (newCategoryName.isNotBlank()) {
                                        val newId = onCreateCategory(newCategoryName, targetKind)
                                        selectedCategory = Category(
                                            id = newId,
                                            name = newCategoryName.trim(),
                                            kind = targetKind,
                                            icon = if (targetKind == CategoryKind.INCOME) "coins" else "tag",
                                            color = if (targetKind == CategoryKind.INCOME) "#15803D" else "#DC2626",
                                            isDefault = false,
                                            isArchived = false
                                        )
                                        newCategoryName = ""
                                        showNewCategoryInput = false
                                    }
                                },
                                modifier = Modifier.height(FlatTokens.ButtonHeight),
                                shape = RoundedCornerShape(FlatTokens.ControlRadius),
                                elevation = flatButtonElevation(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Text("Add")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val catId = selectedCategory?.id
                        ?: dynamicCategories.firstOrNull()?.id
                        ?: if (selectedTabIndex == 0) "cat_food" else "cat_salary"
                    val resolvedSource = if (isCreditCard && currentType == TransactionType.INCOME) {
                        TransactionSource.CC_REPAYMENT
                    } else {
                        TransactionSource.MANUAL
                    }
                    onConfirm(title, amountText, currentType, catId, selectedAccountId, resolvedSource)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(FlatTokens.ControlRadius),
                elevation = flatButtonElevation(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                enabled = amountText.isNotBlank()
            ) {
                val actionLabel = if (isCreditCard) {
                    if (selectedTabIndex == 0) "card expense" else "repayment"
                } else {
                    if (selectedTabIndex == 0) "expense" else "income"
                }
                Text(
                    text = "Save $actionLabel",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        },
        dismissButton = null
    )
}
