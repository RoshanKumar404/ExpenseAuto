package com.example.expenseauto.core.model

/**
 * Category domain model for organizing expenses and incomes.
 */
data class Category(
    val id: String,
    val name: String,
    val kind: CategoryKind,
    val icon: String,
    val color: String,
    val isDefault: Boolean = false,
    val isArchived: Boolean = false
)
