package com.example.expenseauto.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expenseauto.core.data.repository.CategoryRepository
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.CategoryKind
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

data class CategoriesUiState(
    val categories: List<Category> = emptyList()
)

class CategoriesViewModel(
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    val uiState: StateFlow<CategoriesUiState> = categoryRepository.observeAllCategories()
        .map { CategoriesUiState(categories = it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = CategoriesUiState()
        )

    fun addCategory(name: String, kind: CategoryKind, icon: String = "tag", color: String = "#607D8B") {
        if (name.isBlank()) return
        viewModelScope.launch {
            val category = Category(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                kind = kind,
                icon = icon,
                color = color
            )
            categoryRepository.addCategory(category)
        }
    }

    fun toggleArchive(id: String, currentArchivedState: Boolean) {
        viewModelScope.launch {
            categoryRepository.archiveCategory(id, !currentArchivedState)
        }
    }

    class Factory(
        private val categoryRepository: CategoryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CategoriesViewModel(categoryRepository) as T
        }
    }
}
