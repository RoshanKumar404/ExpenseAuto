package com.example.expenseauto.ui.screen

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.CategoryKind
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.ui.theme.ExpenseRed
import com.example.expenseauto.ui.theme.IncomeGreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditTransactionDialog(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (title: String, amountText: String, type: TransactionType, categoryId: String) -> Unit,
    onCreateCategory: ((name: String, kind: CategoryKind) -> String)? = null
) {
    // 0 = Expense, 1 = Income
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val currentType = if (selectedTabIndex == 0) TransactionType.EXPENSE else TransactionType.INCOME
    val targetKind = if (selectedTabIndex == 0) CategoryKind.EXPENSE else CategoryKind.INCOME

    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }

    // Dynamically filter categories based on active tab
    val dynamicCategories = remember(categories, targetKind) {
        categories.filter { it.kind == targetKind }
    }

    var selectedCategory by remember { mutableStateOf<Category?>(null) }
    var expandedDropdown by remember { mutableStateOf(false) }

    // Dynamic new category inline creation
    var showNewCategoryInput by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }

    // Auto-update selected category when switching tabs
    LaunchedEffect(targetKind, dynamicCategories) {
        if (selectedCategory?.kind != targetKind) {
            selectedCategory = dynamicCategories.firstOrNull()
        }
    }

    val tabColor by animateColorAsState(
        targetValue = if (selectedTabIndex == 0) ExpenseRed else IncomeGreen,
        label = "tabColor"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "Add Transaction",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                // Modern 2-Tab Selector: Expense vs Income
                TabRow(
                    selectedTabIndex = selectedTabIndex,
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicator = { tabPositions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                            color = tabColor,
                            height = 3.dp
                        )
                    },
                    modifier = Modifier.clip(RoundedCornerShape(8.dp))
                ) {
                    Tab(
                        selected = selectedTabIndex == 0,
                        onClick = {
                            selectedTabIndex = 0
                            showNewCategoryInput = false
                        },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "💸 Expense",
                                    fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedTabIndex == 0) ExpenseRed else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                    Tab(
                        selected = selectedTabIndex == 1,
                        onClick = {
                            selectedTabIndex = 1
                            showNewCategoryInput = false
                        },
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "💰 Income",
                                    fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selectedTabIndex == 1) IncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                // Title / Description
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(if (selectedTabIndex == 0) "Merchant / Title" else "Source / Title")
                    },
                    placeholder = {
                        Text(if (selectedTabIndex == 0) "e.g. Swiggy, Groceries, Amazon" else "e.g. Salary, Client Payout, Dividend")
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Amount
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amountText = input
                        }
                    },
                    label = { Text("Amount (₹)") },
                    placeholder = { Text("0.00") },
                    leadingIcon = {
                        Text(
                            text = "₹",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = tabColor,
                            modifier = Modifier.padding(start = 12.dp)
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = tabColor,
                        focusedLabelColor = tabColor
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Dynamic Category Dropdown
                ExposedDropdownMenuBox(
                    expanded = expandedDropdown,
                    onExpandedChange = { expandedDropdown = !expandedDropdown }
                ) {
                    OutlinedTextField(
                        value = selectedCategory?.name ?: "Select Category",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category (${if (selectedTabIndex == 0) "Expense" else "Income"})") },
                        leadingIcon = {
                            selectedCategory?.let { cat ->
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(runCatching { Color(android.graphics.Color.parseColor(cat.color)) }.getOrDefault(tabColor))
                                )
                            }
                        },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expandedDropdown) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )

                    ExposedDropdownMenu(
                        expanded = expandedDropdown,
                        onDismissRequest = { expandedDropdown = false }
                    ) {
                        dynamicCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(runCatching { Color(android.graphics.Color.parseColor(cat.color)) }.getOrDefault(Color.Gray))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(cat.name)
                                    }
                                },
                                onClick = {
                                    selectedCategory = cat
                                    expandedDropdown = false
                                }
                            )
                        }

                        // Dynamic Category addition option
                        if (onCreateCategory != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "+ New ${if (selectedTabIndex == 0) "Expense" else "Income"} Category",
                                        color = tabColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                },
                                onClick = {
                                    expandedDropdown = false
                                    showNewCategoryInput = true
                                }
                            )
                        }
                    }
                }

                // Inline custom category creation if triggered
                if (showNewCategoryInput && onCreateCategory != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = newCategoryName,
                            onValueChange = { newCategoryName = it },
                            label = { Text("New Category Name") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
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
                                        color = if (targetKind == CategoryKind.INCOME) "#2E7D32" else "#E53935",
                                        isDefault = false,
                                        isArchived = false
                                    )
                                    newCategoryName = ""
                                    showNewCategoryInput = false
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = tabColor)
                        ) {
                            Text("Add")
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
                    onConfirm(title, amountText, currentType, catId)
                },
                colors = ButtonDefaults.buttonColors(containerColor = tabColor),
                enabled = amountText.isNotBlank()
            ) {
                Text("Save ${if (selectedTabIndex == 0) "Expense" else "Income"}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
