package com.example.expenseauto.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expenseauto.core.common.AppResult
import com.example.expenseauto.core.data.repository.CategoryRepository
import com.example.expenseauto.core.data.repository.CreditCardRepository
import com.example.expenseauto.core.data.repository.PendingTransactionRepository
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.PendingTransaction
import com.example.expenseauto.core.model.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PendingQueueUiState(
    val pendingList: List<PendingTransaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val isProcessing: Boolean = false,
    val message: String? = null
)

class PendingQueueViewModel(
    private val pendingRepository: PendingTransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val creditCardRepository: CreditCardRepository? = null
) : ViewModel() {

    private val _isProcessing = MutableStateFlow(false)
    private val _message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<PendingQueueUiState> = combine(
        pendingRepository.observePendingTransactions(),
        categoryRepository.observeActiveCategories(),
        _isProcessing,
        _message
    ) { pendingList, categories, isProcessing, msg ->
        PendingQueueUiState(
            pendingList = pendingList.distinctBy { it.id },
            categories = categories,
            isProcessing = isProcessing,
            message = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PendingQueueUiState()
    )

    fun approve(pendingId: String, categoryId: String, customTitle: String? = null) {
        viewModelScope.launch {
            _isProcessing.value = true
            when (val res = pendingRepository.approvePendingTransaction(pendingId, categoryId, customTitle)) {
                is AppResult.Success -> _message.value = "Transaction approved!"
                is AppResult.Error -> _message.value = res.throwable.message ?: "Failed to approve"
            }
            _isProcessing.value = false
        }
    }

    fun editAndApprove(
        pendingId: String,
        categoryId: String,
        title: String,
        amountPaise: Long,
        type: TransactionType
    ) {
        viewModelScope.launch {
            _isProcessing.value = true
            when (val res = pendingRepository.editAndApprovePendingTransaction(
                pendingId, categoryId, title, amountPaise, type
            )) {
                is AppResult.Success -> _message.value = "Transaction updated and approved!"
                is AppResult.Error -> _message.value = res.throwable.message ?: "Failed to approve"
            }
            _isProcessing.value = false
        }
    }

    fun reject(pendingId: String) {
        viewModelScope.launch {
            _isProcessing.value = true
            when (val res = pendingRepository.rejectPendingTransaction(pendingId)) {
                is AppResult.Success -> _message.value = "Item rejected"
                is AppResult.Error -> _message.value = res.throwable.message ?: "Failed to reject"
            }
            _isProcessing.value = false
        }
    }

    fun bulkApprove(items: List<Pair<String, String>>) {
        viewModelScope.launch {
            _isProcessing.value = true
            var count = 0
            for ((id, catId) in items) {
                if (pendingRepository.approvePendingTransaction(id, catId) is AppResult.Success) {
                    count++
                }
            }
            _message.value = "$count transaction(s) approved!"
            _isProcessing.value = false
        }
    }

    fun bulkReject(pendingIds: List<String>) {
        viewModelScope.launch {
            _isProcessing.value = true
            var count = 0
            for (id in pendingIds) {
                if (pendingRepository.rejectPendingTransaction(id) is AppResult.Success) {
                    count++
                }
            }
            _message.value = "$count item(s) rejected"
            _isProcessing.value = false
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    class Factory(
        private val pendingRepository: PendingTransactionRepository,
        private val categoryRepository: CategoryRepository,
        private val creditCardRepository: CreditCardRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PendingQueueViewModel(pendingRepository, categoryRepository, creditCardRepository) as T
        }
    }
}
