package com.example.expenseauto.core.data.repository

import com.example.expenseauto.core.common.AppResult
import com.example.expenseauto.core.common.SystemTimeProvider
import com.example.expenseauto.core.common.TimeProvider
import com.example.expenseauto.core.database.dao.AccountDao
import com.example.expenseauto.core.database.dao.TransactionDao
import com.example.expenseauto.core.database.dao.TransactionLinkDao
import com.example.expenseauto.core.database.entity.TransactionEntity
import com.example.expenseauto.core.database.entity.TransactionLinkEntity
import com.example.expenseauto.core.model.LinkKind
import com.example.expenseauto.core.model.PeriodSummary
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionLink
import com.example.expenseauto.core.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import java.util.UUID

interface TransactionRepository {
    fun observeAllTransactions(): Flow<List<Transaction>>
    fun observeTransactionsByPeriod(startMillis: Long, endMillis: Long): Flow<List<Transaction>>
    suspend fun getTransactionById(id: String): Transaction?
    suspend fun addTransaction(transaction: Transaction): String
    suspend fun updateTransaction(transaction: Transaction)
    suspend fun softDeleteTransaction(id: String)
    suspend fun deleteTransactionCompletely(id: String)

    fun observeRecordedBalance(startMillis: Long, endMillis: Long): Flow<Long>
    fun observeIncomeTotal(startMillis: Long, endMillis: Long): Flow<Long>
    fun observeExpenseTotal(startMillis: Long, endMillis: Long): Flow<Long>
    fun observePeriodSummary(startMillis: Long, endMillis: Long): Flow<PeriodSummary>
    suspend fun getPeriodSummarySync(startMillis: Long, endMillis: Long): PeriodSummary

    suspend fun getNetExpenseForTransaction(transactionId: String): Long
    fun observeLinksForOriginal(originalId: String): Flow<List<TransactionLink>>
    suspend fun linkTransactions(originalId: String, relatedId: String, kind: LinkKind, amountPaise: Long): AppResult<String>
    suspend fun unlinkTransactions(linkId: String): AppResult<Unit>
}

class TransactionRepositoryImpl(
    private val transactionDao: TransactionDao,
    private val accountDao: AccountDao,
    private val transactionLinkDao: TransactionLinkDao,
    private val timeProvider: TimeProvider = SystemTimeProvider()
) : TransactionRepository {

    override fun observeAllTransactions(): Flow<List<Transaction>> {
        return transactionDao.observeAll().map { list -> list.map { it.toDomain() } }
    }

    override fun observeTransactionsByPeriod(startMillis: Long, endMillis: Long): Flow<List<Transaction>> {
        return transactionDao.observeByPeriod(startMillis, endMillis).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getTransactionById(id: String): Transaction? {
        return transactionDao.getById(id)?.toDomain()
    }

    override suspend fun addTransaction(transaction: Transaction): String {
        val id = transaction.id.ifBlank { UUID.randomUUID().toString() }
        val entity = transaction.toEntity(id)
        transactionDao.insert(entity)
        return id
    }

    override suspend fun updateTransaction(transaction: Transaction) {
        transactionDao.update(transaction.toEntity())
    }

    override suspend fun softDeleteTransaction(id: String) {
        transactionDao.softDelete(id, timeProvider.nowMillis())
    }

    override suspend fun deleteTransactionCompletely(id: String) {
        transactionLinkDao.deleteLinksForTransaction(id)
        transactionDao.deleteHard(id)
    }

    override fun observePeriodSummary(startMillis: Long, endMillis: Long): Flow<PeriodSummary> {
        val openingFlow = if (startMillis <= 0L) {
            accountDao.observeTotalOpeningBalance()
        } else {
            combine(
                accountDao.observeTotalOpeningBalance(),
                transactionDao.observeCumulativeCashflowBefore(startMillis)
            ) { baseOpening, priorCashflow -> baseOpening + priorCashflow }
        }

        val aggregateFlow = transactionDao.observePeriodAggregate(startMillis, endMillis)

        return combine(openingFlow, aggregateFlow) { opening, agg ->
            val netExpense = maxOf(0L, agg.grossExpense - agg.linkedRefunds)
            val recordedBalance = opening + agg.ordinaryIncome - netExpense + agg.adjustments
            PeriodSummary(
                openingBalancePaise = opening,
                grossIncomePaise = agg.grossIncome,
                ordinaryIncomePaise = agg.ordinaryIncome,
                grossExpensePaise = agg.grossExpense,
                netExpensePaise = netExpense,
                linkedRefundsPaise = agg.linkedRefunds,
                adjustmentsPaise = agg.adjustments,
                recordedBalancePaise = recordedBalance
            )
        }
    }

    override suspend fun getPeriodSummarySync(startMillis: Long, endMillis: Long): PeriodSummary {
        val baseOpening = accountDao.getTotalOpeningBalanceSync()
        val priorCashflow = if (startMillis <= 0L) 0L else transactionDao.getCumulativeCashflowBeforeSync(startMillis)
        val opening = baseOpening + priorCashflow
        val agg = transactionDao.getPeriodAggregateSync(startMillis, endMillis)
        val netExpense = maxOf(0L, agg.grossExpense - agg.linkedRefunds)
        val recordedBalance = opening + agg.ordinaryIncome - netExpense + agg.adjustments

        return PeriodSummary(
            openingBalancePaise = opening,
            grossIncomePaise = agg.grossIncome,
            ordinaryIncomePaise = agg.ordinaryIncome,
            grossExpensePaise = agg.grossExpense,
            netExpensePaise = netExpense,
            linkedRefundsPaise = agg.linkedRefunds,
            adjustmentsPaise = agg.adjustments,
            recordedBalancePaise = recordedBalance
        )
    }

    override fun observeIncomeTotal(startMillis: Long, endMillis: Long): Flow<Long> {
        return observePeriodSummary(startMillis, endMillis).map { it.ordinaryIncomePaise }
    }

    override fun observeExpenseTotal(startMillis: Long, endMillis: Long): Flow<Long> {
        return observePeriodSummary(startMillis, endMillis).map { it.netExpensePaise }
    }

    override fun observeRecordedBalance(startMillis: Long, endMillis: Long): Flow<Long> {
        return observePeriodSummary(startMillis, endMillis).map { it.recordedBalancePaise }
    }

    override suspend fun getNetExpenseForTransaction(transactionId: String): Long {
        val tx = transactionDao.getById(transactionId) ?: return 0L
        if (tx.type != TransactionType.EXPENSE) return 0L
        val linkedRefunds = transactionLinkDao.getSumLinkedPaiseForOriginal(transactionId)
        return maxOf(0L, tx.amountPaise - linkedRefunds)
    }

    override fun observeLinksForOriginal(originalId: String): Flow<List<TransactionLink>> {
        return transactionLinkDao.observeLinksForOriginal(originalId).map { list ->
            list.map { it.toDomain() }
        }
    }

    override suspend fun linkTransactions(
        originalId: String,
        relatedId: String,
        kind: LinkKind,
        amountPaise: Long
    ): AppResult<String> {
        val original = transactionDao.getById(originalId)
            ?: return AppResult.Error(IllegalArgumentException("Original transaction not found: $originalId"))
        val related = transactionDao.getById(relatedId)
            ?: return AppResult.Error(IllegalArgumentException("Related transaction not found: $relatedId"))

        val currentLinked = transactionLinkDao.getSumLinkedPaiseForOriginal(originalId)
        if (currentLinked + amountPaise > original.amountPaise) {
            return AppResult.Error(IllegalArgumentException("Linked refund amount ($amountPaise) exceeds remaining expense balance (${original.amountPaise - currentLinked})"))
        }

        val linkId = UUID.randomUUID().toString()
        val entity = TransactionLinkEntity(
            id = linkId,
            originalId = originalId,
            relatedId = relatedId,
            kind = kind,
            amountPaise = amountPaise
        )
        transactionLinkDao.insert(entity)
        return AppResult.Success(linkId)
    }

    override suspend fun unlinkTransactions(linkId: String): AppResult<Unit> {
        transactionLinkDao.deleteById(linkId)
        return AppResult.Success(Unit)
    }

    private fun TransactionEntity.toDomain() = Transaction(
        id = id,
        amountPaise = amountPaise,
        type = type,
        categoryId = categoryId,
        title = title,
        merchant = merchant,
        occurredAt = occurredAt,
        zoneId = zoneId,
        accountId = accountId,
        source = source,
        fromPendingId = fromPendingId,
        deletedAt = deletedAt,
        paymentMode = paymentMode,
        reportedBalancePaise = reportedBalancePaise
    )

    private fun Transaction.toEntity(overrideId: String = id) = TransactionEntity(
        id = overrideId,
        amountPaise = amountPaise,
        type = type,
        categoryId = categoryId,
        title = title,
        merchant = merchant,
        occurredAt = occurredAt,
        zoneId = zoneId.ifBlank { ZoneId.systemDefault().id },
        accountId = accountId.ifBlank { "primary_account" },
        source = source,
        fromPendingId = fromPendingId,
        deletedAt = deletedAt,
        paymentMode = paymentMode,
        reportedBalancePaise = reportedBalancePaise
    )

    private fun TransactionLinkEntity.toDomain() = TransactionLink(
        id = id,
        originalId = originalId,
        relatedId = relatedId,
        kind = kind,
        amountPaise = amountPaise
    )
}
