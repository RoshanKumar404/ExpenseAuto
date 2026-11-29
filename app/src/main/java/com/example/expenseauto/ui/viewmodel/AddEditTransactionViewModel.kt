package com.example.expenseauto.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.expenseauto.core.common.SystemTimeProvider
import com.example.expenseauto.core.common.TimeProvider
import com.example.expenseauto.core.data.repository.CategoryRepository
import com.example.expenseauto.core.data.repository.CreditCardRepository
import com.example.expenseauto.core.data.repository.TransactionRepository
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.Category
import com.example.expenseauto.core.model.PaymentMode
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.UUID
import kotlin.math.roundToLong

data class AddTransactionUiState(
    val categories: List<Category> = emptyList()
)

class AddEditTransactionViewModel(
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val creditCardRepository: CreditCardRepository? = null,
    private val timeProvider: TimeProvider = SystemTimeProvider()
) : ViewModel() {

    val uiState: StateFlow<AddTransactionUiState> = categoryRepository.observeActiveCategories()
        .map { AddTransactionUiState(categories = it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AddTransactionUiState()
        )

    fun addManualTransaction(
        title: String,
        amountText: String,
        type: TransactionType,
        categoryId: String,
        merchant: String? = null,
        accountId: String = AccountIds.PRIMARY_BANK,
        source: TransactionSource = TransactionSource.MANUAL
    ) {
        val amountDouble = amountText.toDoubleOrNull() ?: return
        if (amountDouble <= 0) return
        val amountPaise = (amountDouble * 100.0).roundToLong()

        viewModelScope.launch {
            val transaction = Transaction(
                id = UUID.randomUUID().toString(),
                amountPaise = amountPaise,
                type = type,
                categoryId = categoryId,
                title = title.ifBlank { merchant ?: type.name },
                merchant = merchant,
                occurredAt = timeProvider.nowMillis(),
                zoneId = ZoneId.systemDefault().id,
                accountId = accountId,
                source = source,
                fromPendingId = null,
                paymentMode = if (accountId == AccountIds.CREDIT_CARD) PaymentMode.CREDIT_CARD else PaymentMode.OTHER
            )
            if (accountId == AccountIds.CREDIT_CARD && creditCardRepository != null) {
                creditCardRepository.addTransaction(transaction)
            } else {
                transactionRepository.addTransaction(transaction)
            }
        }
    }

    fun createCategory(name: String, kind: com.example.expenseauto.core.model.CategoryKind): String {
        val id = "cat_" + UUID.randomUUID().toString().take(8)
        val icon = if (kind == com.example.expenseauto.core.model.CategoryKind.INCOME) "coins" else "tag"
        val color = if (kind == com.example.expenseauto.core.model.CategoryKind.INCOME) "#2E7D32" else "#E53935"
        val category = Category(
            id = id,
            name = name.trim(),
            kind = kind,
            icon = icon,
            color = color,
            isDefault = false,
            isArchived = false
        )
        viewModelScope.launch {
            categoryRepository.addCategory(category)
        }
        return id
    }

    class Factory(
        private val transactionRepository: TransactionRepository,
        private val categoryRepository: CategoryRepository,
        private val creditCardRepository: CreditCardRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AddEditTransactionViewModel(transactionRepository, categoryRepository, creditCardRepository) as T
        }
    }
}
