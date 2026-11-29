package com.example.expenseauto.core.data.repository

import com.example.expenseauto.core.common.AppResult
import com.example.expenseauto.core.database.dao.CreditCardDao
import com.example.expenseauto.core.database.entity.CreditCardPendingEntity
import com.example.expenseauto.core.database.entity.CreditCardTransactionEntity
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.ParsedEvent
import com.example.expenseauto.core.model.PaymentMode
import com.example.expenseauto.core.model.PendingStatus
import com.example.expenseauto.core.model.PendingTransaction
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.parser.DedupMatchResult
import com.example.expenseauto.parser.DeduplicationEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.ZoneId
import java.util.UUID
import kotlin.math.abs

interface CreditCardRepository {
    fun observePendingTransactions(): Flow<List<PendingTransaction>>
    fun countPending(): Flow<Int>
    suspend fun getPendingById(id: String): PendingTransaction?
    fun observeAllTransactions(): Flow<List<Transaction>>
    suspend fun getAllTransactionsSync(): List<Transaction>
    suspend fun addTransaction(transaction: Transaction): String
    suspend fun deleteTransaction(id: String)
    suspend fun enqueueParsedEvent(
        parsed: ParsedEvent,
        fingerprint: String,
        evidence: String,
        suggestedCategoryId: String?
    ): String?

    suspend fun rejectMatchingFailedEvent(parsed: ParsedEvent): Boolean
    suspend fun approvePendingTransaction(
        pendingId: String,
        categoryId: String,
        customTitle: String? = null
    ): AppResult<String>

    suspend fun editAndApprovePendingTransaction(
        pendingId: String,
        categoryId: String,
        title: String,
        amountPaise: Long,
        type: TransactionType
    ): AppResult<String>

    suspend fun rejectPendingTransaction(pendingId: String): AppResult<Unit>
}

class CreditCardRepositoryImpl(
    private val creditCardDao: CreditCardDao,
    private val accountRepository: AccountRepository? = null
) : CreditCardRepository {

    override fun observePendingTransactions(): Flow<List<PendingTransaction>> {
        return creditCardDao.observePending().map { list -> list.map { it.toDomain() } }
    }

    override fun countPending(): Flow<Int> = creditCardDao.countPending()

    override suspend fun getPendingById(id: String): PendingTransaction? {
        return creditCardDao.getPendingById(id)?.toDomain()
    }

    override fun observeAllTransactions(): Flow<List<Transaction>> {
        return creditCardDao.observeAllTransactions().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun getAllTransactionsSync(): List<Transaction> {
        return creditCardDao.getAllTransactionsSync().map { it.toDomain() }
    }

    override suspend fun addTransaction(transaction: Transaction): String {
        val id = transaction.id.ifBlank { UUID.randomUUID().toString() }
        val entity = CreditCardTransactionEntity(
            id = id,
            amountPaise = transaction.amountPaise,
            type = transaction.type,
            categoryId = transaction.categoryId,
            title = transaction.title,
            merchant = transaction.merchant,
            occurredAt = transaction.occurredAt,
            zoneId = transaction.zoneId.ifBlank { ZoneId.systemDefault().id },
            source = transaction.source,
            paymentMode = PaymentMode.CREDIT_CARD,
            reportedLimitPaise = transaction.reportedBalancePaise,
            fromPendingId = transaction.fromPendingId,
            deletedAt = transaction.deletedAt
        )
        creditCardDao.insertTransaction(entity)
        return id
    }

    override suspend fun deleteTransaction(id: String) {
        creditCardDao.deleteTransactionHard(id)
    }

    override suspend fun enqueueParsedEvent(
        parsed: ParsedEvent,
        fingerprint: String,
        evidence: String,
        suggestedCategoryId: String?
    ): String? {
        val existing = creditCardDao.findPendingByFingerprint(fingerprint)
        if (existing != null) return null

        val recentPending = creditCardDao.getPendingSync().filter {
            abs(it.occurredAt - parsed.occurredAt) <= DeduplicationEngine.FIVE_MINUTES_MILLIS
        }

        var isPossibleDuplicate = false
        for (candidate in recentPending) {
            val matchResult = DeduplicationEngine.evaluateMatch(parsed, candidate.toDomain())
            if (matchResult == DedupMatchResult.MERGE) {
                val enrichedRefId = candidate.refId ?: parsed.refId
                val enrichedMerchant = candidate.merchant ?: parsed.merchant
                val enrichedEvidence = "${candidate.evidenceJson} | ${parsed.rawTextSafeExcerpt}".take(200)
                creditCardDao.updatePending(
                    candidate.copy(
                        refId = enrichedRefId,
                        merchant = enrichedMerchant,
                        reportedLimitPaise = parsed.availableCreditLimitPaise ?: candidate.reportedLimitPaise,
                        evidenceJson = enrichedEvidence
                    )
                )
                return candidate.id
            } else if (matchResult == DedupMatchResult.POSSIBLE_DUPLICATE) {
                isPossibleDuplicate = true
            }
        }

        val pendingId = UUID.randomUUID().toString()
        val direction = when (parsed.type) {
            EventType.CC_REPAYMENT, EventType.REFUND, EventType.REVERSAL, EventType.CREDIT -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }
        val finalEvidence = if (isPossibleDuplicate) "[Possible Duplicate] $evidence" else evidence
        val entity = CreditCardPendingEntity(
            id = pendingId,
            fingerprint = fingerprint,
            refId = parsed.refId,
            amountPaise = parsed.amountPaise,
            direction = direction,
            eventType = parsed.type,
            merchant = parsed.merchant,
            accountHint = parsed.accountHint,
            occurredAt = parsed.occurredAt,
            categoryId = suggestedCategoryId,
            confidence = parsed.confidence,
            needsReview = parsed.confidence < 0.85f || isPossibleDuplicate,
            status = PendingStatus.PENDING,
            paymentMode = PaymentMode.CREDIT_CARD,
            reportedLimitPaise = parsed.availableCreditLimitPaise,
            evidenceJson = finalEvidence
        )
        val rowId = creditCardDao.insertPendingOrIgnore(entity)
        return if (rowId != -1L) pendingId else null
    }

    override suspend fun rejectMatchingFailedEvent(parsed: ParsedEvent): Boolean {
        val refId = parsed.refId
        val matching = if (!refId.isNullOrBlank()) {
            creditCardDao.findPendingByRefId(refId).firstOrNull { it.status == PendingStatus.PENDING }
        } else {
            creditCardDao.getPendingSync().firstOrNull { candidate ->
                candidate.status == PendingStatus.PENDING &&
                    candidate.direction == TransactionType.EXPENSE &&
                    (parsed.amountPaise <= 0L || candidate.amountPaise == parsed.amountPaise) &&
                    abs(candidate.occurredAt - parsed.occurredAt) <= DeduplicationEngine.FIVE_MINUTES_MILLIS &&
                    (!candidate.merchant.isNullOrBlank() && candidate.merchant.equals(parsed.merchant, ignoreCase = true) ||
                        candidate.accountHint == parsed.accountHint)
            }
        } ?: return false

        val updated = creditCardDao.updatePendingStatusAtomic(
            id = matching.id,
            fromStatus = PendingStatus.PENDING,
            toStatus = PendingStatus.REJECTED
        )
        if (updated > 0) {
            creditCardDao.updatePending(
                matching.copy(
                    status = PendingStatus.REJECTED,
                    evidenceJson = "[Failed Payment] ${parsed.rawTextSafeExcerpt}".take(200)
                )
            )
            return true
        }
        return false
    }

    override suspend fun approvePendingTransaction(
        pendingId: String,
        categoryId: String,
        customTitle: String?
    ): AppResult<String> {
        val pendingEntity = creditCardDao.getPendingById(pendingId)
            ?: return AppResult.Error(IllegalArgumentException("CC pending item not found: $pendingId"))

        val updated = creditCardDao.updatePendingStatusAtomic(
            id = pendingId,
            fromStatus = PendingStatus.PENDING,
            toStatus = PendingStatus.APPROVED
        )
        if (updated == 0) {
            return AppResult.Error(IllegalStateException("Already approved or handled"))
        }

        val txId = UUID.randomUUID().toString()
        val mappedType = when (pendingEntity.eventType) {
            EventType.CC_REPAYMENT, EventType.REFUND, EventType.REVERSAL, EventType.CREDIT -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }
        val source = when (pendingEntity.eventType) {
            EventType.REFUND -> TransactionSource.REFUND
            EventType.REVERSAL -> TransactionSource.REVERSAL
            EventType.CC_REPAYMENT -> TransactionSource.CC_REPAYMENT
            else -> TransactionSource.NOTIFICATION
        }
        val title = customTitle?.ifBlank { null }
            ?: pendingEntity.merchant
            ?: if (pendingEntity.eventType == EventType.CC_REPAYMENT) "Credit Card Repayment" else "Credit Card Spend"

        creditCardDao.insertTransaction(
            CreditCardTransactionEntity(
                id = txId,
                amountPaise = pendingEntity.amountPaise,
                type = mappedType,
                categoryId = categoryId,
                title = title,
                merchant = pendingEntity.merchant,
                occurredAt = pendingEntity.occurredAt,
                zoneId = ZoneId.systemDefault().id,
                source = source,
                paymentMode = pendingEntity.paymentMode,
                reportedLimitPaise = pendingEntity.reportedLimitPaise,
                fromPendingId = pendingId
            )
        )

        calibrateIfSynced(pendingEntity.occurredAt)
        return AppResult.Success(txId)
    }

    override suspend fun editAndApprovePendingTransaction(
        pendingId: String,
        categoryId: String,
        title: String,
        amountPaise: Long,
        type: TransactionType
    ): AppResult<String> {
        val pendingEntity = creditCardDao.getPendingById(pendingId)
            ?: return AppResult.Error(IllegalArgumentException("CC pending item not found: $pendingId"))

        val updated = creditCardDao.updatePendingStatusAtomic(
            id = pendingId,
            fromStatus = PendingStatus.PENDING,
            toStatus = PendingStatus.APPROVED
        )
        if (updated == 0) {
            return AppResult.Error(IllegalStateException("Already approved or handled"))
        }

        val txId = UUID.randomUUID().toString()
        val source = when (pendingEntity.eventType) {
            EventType.REFUND -> TransactionSource.REFUND
            EventType.REVERSAL -> TransactionSource.REVERSAL
            EventType.CC_REPAYMENT -> TransactionSource.CC_REPAYMENT
            else -> TransactionSource.NOTIFICATION
        }

        creditCardDao.insertTransaction(
            CreditCardTransactionEntity(
                id = txId,
                amountPaise = amountPaise,
                type = type,
                categoryId = categoryId,
                title = title.ifBlank { pendingEntity.merchant ?: "Credit Card Transaction" },
                merchant = pendingEntity.merchant,
                occurredAt = pendingEntity.occurredAt,
                zoneId = ZoneId.systemDefault().id,
                source = source,
                paymentMode = pendingEntity.paymentMode,
                reportedLimitPaise = pendingEntity.reportedLimitPaise,
                fromPendingId = pendingId
            )
        )

        calibrateIfSynced(pendingEntity.occurredAt)
        return AppResult.Success(txId)
    }

    override suspend fun rejectPendingTransaction(pendingId: String): AppResult<Unit> {
        val updated = creditCardDao.updatePendingStatusAtomic(
            id = pendingId,
            fromStatus = PendingStatus.PENDING,
            toStatus = PendingStatus.REJECTED
        )
        return if (updated > 0) AppResult.Success(Unit) else AppResult.Error(IllegalStateException("Cannot reject item"))
    }

    private suspend fun calibrateIfSynced(approvedOccurredAtMillis: Long) {
        val repo = accountRepository ?: return
        val snapshot = repo.getCreditCardSnapshotSync() ?: return
        val availableLimit = snapshot.availableLimitPaise ?: return
        val totalLimit = snapshot.totalLimitPaise ?: return
        if (approvedOccurredAtMillis <= snapshot.updatedAtMillis) {
            val targetOutstanding = maxOf(0L, totalLimit - availableLimit)
            val ccTxs = creditCardDao.getAllTransactionsSync()
            val spent = ccTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
            val repaid = ccTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
            repo.calibrateCreditCardDue(targetOutstanding, spent - repaid)
        }
    }

    private fun CreditCardPendingEntity.toDomain() = PendingTransaction(
        id = id,
        fingerprint = fingerprint,
        refId = refId,
        amountPaise = amountPaise,
        direction = direction,
        eventType = eventType,
        merchant = merchant,
        accountHint = accountHint,
        occurredAt = occurredAt,
        categoryId = categoryId,
        confidence = confidence,
        needsReview = needsReview,
        status = status,
        evidenceJson = evidenceJson,
        accountId = AccountIds.CREDIT_CARD,
        paymentMode = paymentMode,
        reportedBalancePaise = reportedLimitPaise
    )

    private fun CreditCardTransactionEntity.toDomain() = Transaction(
        id = id,
        amountPaise = amountPaise,
        type = type,
        categoryId = categoryId,
        title = title,
        merchant = merchant,
        occurredAt = occurredAt,
        zoneId = zoneId,
        accountId = AccountIds.CREDIT_CARD,
        source = source,
        fromPendingId = fromPendingId,
        deletedAt = deletedAt,
        paymentMode = paymentMode,
        reportedBalancePaise = reportedLimitPaise
    )
}
