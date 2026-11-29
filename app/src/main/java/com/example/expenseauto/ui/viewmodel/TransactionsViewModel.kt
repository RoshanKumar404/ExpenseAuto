package com.example.expenseauto.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expenseauto.core.data.repository.CategoryRepository
import com.example.expenseauto.core.data.repository.CreditCardRepository
import com.example.expenseauto.core.data.repository.TransactionRepository
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AccountScopeFilter {
    ALL,
    BANK_DEBIT,
    CREDIT_CARD
}

data class TransactionsUiState(
    val transactions: List<Transaction> = emptyList(),
    val categoriesMap: Map<String, Category> = emptyMap(),
    val selectedTypeFilter: TransactionType? = null,
    val selectedCategoryFilter: String? = null,
    val selectedAccountScope: AccountScopeFilter = AccountScopeFilter.ALL
)

class TransactionsViewModel(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val creditCardRepository: CreditCardRepository? = null
) : ViewModel() {

    private val _selectedTypeFilter = MutableStateFlow<TransactionType?>(null)
    private val _selectedCategoryFilter = MutableStateFlow<String?>(null)
    private val _selectedAccountScope = MutableStateFlow(AccountScopeFilter.ALL)

    private val combinedTransactionsFlow = if (creditCardRepository != null) {
        combine(
            transactionRepository.observeAllTransactions(),
            creditCardRepository.observeAllTransactions()
        ) { bankTxs, ccTxs ->
            (bankTxs.filter { it.accountId != AccountIds.CREDIT_CARD } + ccTxs)
                .distinctBy { it.id }
                .sortedByDescending { it.occurredAt }
        }
    } else {
        transactionRepository.observeAllTransactions()
    }

    val uiState: StateFlow<TransactionsUiState> = combine(
        combinedTransactionsFlow,
        categoryRepository.observeAllCategories(),
        _selectedTypeFilter,
        _selectedCategoryFilter,
        _selectedAccountScope
    ) { allTxs, categories, typeFilter, catFilter, accountScope ->
        val filtered = allTxs.filter { tx ->
            val matchesType = typeFilter == null || tx.type == typeFilter
            val matchesCat = catFilter == null || tx.categoryId == catFilter
            val matchesScope = when (accountScope) {
                AccountScopeFilter.ALL -> true
                AccountScopeFilter.BANK_DEBIT -> tx.accountId != AccountIds.CREDIT_CARD
                AccountScopeFilter.CREDIT_CARD -> tx.accountId == AccountIds.CREDIT_CARD
            }
            matchesType && matchesCat && matchesScope
        }
        TransactionsUiState(
            transactions = filtered,
            categoriesMap = categories.associateBy { it.id },
            selectedTypeFilter = typeFilter,
            selectedCategoryFilter = catFilter,
            selectedAccountScope = accountScope
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TransactionsUiState()
    )

    fun setTypeFilter(type: TransactionType?) {
        _selectedTypeFilter.value = type
    }

    fun setAccountScopeFilter(scope: AccountScopeFilter) {
        _selectedAccountScope.value = scope
    }

    fun setCategoryFilter(categoryId: String?) {
        _selectedCategoryFilter.value = categoryId
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            transactionRepository.deleteTransactionCompletely(id)
            creditCardRepository?.deleteTransaction(id)
        }
    }

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val categoryRepository: CategoryRepository,
        private val creditCardRepository: CreditCardRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TransactionsViewModel(transactionRepository, categoryRepository, creditCardRepository) as T
        }
    }
}
