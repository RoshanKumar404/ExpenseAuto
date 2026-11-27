package com.example.expenseauto.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expenseauto.core.data.repository.CategoryRepository
import com.example.expenseauto.core.data.repository.TransactionRepository
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionsUiState(
    val transactions: List<Transaction> = emptyList(),
    val categoriesMap: Map<String, Category> = emptyMap(),
    val selectedTypeFilter: TransactionType? = null,
    val selectedCategoryFilter: String? = null
)

class TransactionsViewModel(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository
) : ViewModel() {

    private val _selectedTypeFilter = MutableStateFlow<TransactionType?>(null)
    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TransactionsUiState> = combine(
        transactionRepository.observeAllTransactions(),
        categoryRepository.observeAllCategories(),
        _selectedTypeFilter,
        _selectedCategoryFilter
    ) { allTxs, categories, typeFilter, catFilter ->
        val filtered = allTxs.filter { tx ->
            (typeFilter == null || tx.type == typeFilter) &&
                    (catFilter == null || tx.categoryId == catFilter)
        }
        TransactionsUiState(
            transactions = filtered,
            categoriesMap = categories.associateBy { it.id },
            selectedTypeFilter = typeFilter,
            selectedCategoryFilter = catFilter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TransactionsUiState()
    )

    fun setTypeFilter(type: TransactionType?) {
        _selectedTypeFilter.value = type
    }

    fun setCategoryFilter(categoryId: String?) {
        _selectedCategoryFilter.value = categoryId
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            transactionRepository.deleteTransactionCompletely(id)
        }
    }

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val categoryRepository: CategoryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TransactionsViewModel(transactionRepository, categoryRepository) as T
        }
    }
}
