package com.example.expenseauto.core.data.repository

import com.example.expenseauto.core.database.dao.CategoryDao
import com.example.expenseauto.core.database.entity.CategoryEntity
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.CategoryKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

interface CategoryRepository {
    fun observeActiveCategories(): Flow<List<Category>>
    fun observeAllCategories(): Flow<List<Category>>
    suspend fun getCategoryById(id: String): Category?
    suspend fun seedDefaultCategoriesIfNeeded()
    suspend fun addCategory(category: Category): String
    suspend fun updateCategory(category: Category)
    suspend fun archiveCategory(id: String, isArchived: Boolean)
}

class CategoryRepositoryImpl(
    private val categoryDao: CategoryDao
) : CategoryRepository {

    override fun observeActiveCategories(): Flow<List<Category>> {
        return categoryDao.observeActive().map { list -> list.map { it.toDomain() } }
    }

    override fun observeAllCategories(): Flow<List<Category>> {
        return categoryDao.observeAll().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getCategoryById(id: String): Category? {
        return categoryDao.getById(id)?.toDomain()
    }

    override suspend fun seedDefaultCategoriesIfNeeded() {
        if (categoryDao.count() > 0) return

        val defaults = listOf(
            CategoryEntity("cat_food", "Food & Dining", CategoryKind.EXPENSE, "utensils", "#FF5722", isDefault = true),
            CategoryEntity("cat_groceries", "Groceries", CategoryKind.EXPENSE, "shopping-cart", "#4CAF50", isDefault = true),
            CategoryEntity("cat_shopping", "Shopping", CategoryKind.EXPENSE, "shopping-bag", "#E91E63", isDefault = true),
            CategoryEntity("cat_transport", "Transportation", CategoryKind.EXPENSE, "car", "#2196F3", isDefault = true),
            CategoryEntity("cat_bills", "Bills & Utilities", CategoryKind.EXPENSE, "receipt", "#9C27B0", isDefault = true),
            CategoryEntity("cat_entertainment", "Entertainment", CategoryKind.EXPENSE, "film", "#673AB7", isDefault = true),
            CategoryEntity("cat_medical", "Health & Medical", CategoryKind.EXPENSE, "heart-pulse", "#F44336", isDefault = true),
            CategoryEntity("cat_salary", "Salary", CategoryKind.INCOME, "wallet", "#2E7D32", isDefault = true),
            CategoryEntity("cat_investments", "Investments", CategoryKind.INCOME, "chart-line", "#00897B", isDefault = true),
            CategoryEntity("cat_other_income", "Other Income", CategoryKind.INCOME, "coins", "#00ACC1", isDefault = true)
        )

        categoryDao.insertAll(defaults)
    }

    override suspend fun addCategory(category: Category): String {
        val id = category.id.ifBlank { UUID.randomUUID().toString() }
        val entity = category.toEntity(id)
        categoryDao.insert(entity)
        return id
    }

    override suspend fun updateCategory(category: Category) {
        categoryDao.update(category.toEntity(category.id))
    }

    override suspend fun archiveCategory(id: String, isArchived: Boolean) {
        categoryDao.setArchived(id, isArchived)
    }

    private fun CategoryEntity.toDomain() = Category(
        id = id,
        name = name,
        kind = kind,
        icon = icon,
        color = color,
        isDefault = isDefault,
        isArchived = isArchived
    )

    private fun Category.toEntity(overrideId: String = id) = CategoryEntity(
        id = overrideId,
        name = name,
        kind = kind,
        icon = icon,
        color = color,
        isDefault = isDefault,
        isArchived = isArchived
    )
}
