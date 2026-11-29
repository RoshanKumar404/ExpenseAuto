package com.example.expenseauto.core.data.repository

import com.example.expenseauto.core.common.AppResult
import com.example.expenseauto.core.common.SystemTimeProvider
import com.example.expenseauto.core.common.TimeProvider
import com.example.expenseauto.core.database.dao.PendingTransactionDao
import com.example.expenseauto.core.database.dao.RawEventDao
import com.example.expenseauto.core.database.dao.TransactionDao
import com.example.expenseauto.core.database.dao.TransactionLinkDao
import com.example.expenseauto.core.database.entity.PendingTransactionEntity
import com.example.expenseauto.core.database.entity.RawEventEntity
import com.example.expenseauto.core.database.entity.TransactionEntity
import com.example.expenseauto.core.database.entity.TransactionLinkEntity
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.LinkKind
import com.example.expenseauto.core.model.NotificationRoute
import com.example.expenseauto.core.model.PaymentMode
import com.example.expenseauto.core.model.PendingStatus
import com.example.expenseauto.core.model.PendingTransaction
import com.example.expenseauto.core.model.RawEventStatus
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.parser.FingerprintGenerator
import com.example.expenseauto.parser.ParserEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.time.ZoneId
import java.util.UUID

interface PendingTransactionRepository {
    fun observePendingTransactions(): Flow<List<PendingTransaction>>
    fun countPending(): Flow<Int>
    suspend fun getPendingById(id: String): PendingTransaction?
    suspend fun approvePendingTransaction(
        pendingId: String,
        categoryId: String,
        customTitle: String? = null,
        linkedOriginalId: String? = null
    ): AppResult<String>

    suspend fun editAndApprovePendingTransaction(
        pendingId: String,
        categoryId: String,
        title: String,
        amountPaise: Long,
        type: TransactionType,
        linkedOriginalId: String? = null
    ): AppResult<String>

    suspend fun rejectPendingTransaction(pendingId: String): AppResult<Unit>

    suspend fun purgeZeroAmountPendingItems(): Int

    suspend fun getLinkCandidates(pendingId: String): List<Transaction>

    suspend fun saveRawNotification(
        packageName: String,
        title: String?,
        text: String,
        timestampMillis: Long
    ): String?

    suspend fun processRawEvent(rawEventId: String): AppResult<String?>

    suspend fun getUnprocessedRawEventIds(): List<String>

    suspend fun processRawNotification(
        packageName: String,
        title: String?,
        text: String,
        timestampMillis: Long
    ): AppResult<String?>
}

class PendingTransactionRepositoryImpl(
    private val pendingTransactionDao: PendingTransactionDao,
    private val transactionDao: TransactionDao,
    private val transactionLinkDao: TransactionLinkDao,
    private val rawEventDao: RawEventDao,
    private val reminderStateRepository: ReminderStateRepository,
    private val accountRepository: AccountRepository? = null,
    private val creditCardRepository: CreditCardRepository? = null,
    private val timeProvider: TimeProvider = SystemTimeProvider()
) : PendingTransactionRepository {

    override fun observePendingTransactions(): Flow<List<PendingTransaction>> {
        val bankFlow = pendingTransactionDao.observePending().map { list -> list.map { it.toDomain() } }
        return if (creditCardRepository != null) {
            combine(bankFlow, creditCardRepository.observePendingTransactions()) { bank, cc ->
                (bank + cc).sortedByDescending { it.occurredAt }
            }
        } else {
            bankFlow
        }
    }

    override fun countPending(): Flow<Int> {
        val bankCount = pendingTransactionDao.countPending()
        return if (creditCardRepository != null) {
            combine(bankCount, creditCardRepository.countPending()) { b, c -> b + c }
        } else {
            bankCount
        }
    }

    override suspend fun getPendingById(id: String): PendingTransaction? {
        return pendingTransactionDao.getById(id)?.toDomain()
            ?: creditCardRepository?.getPendingById(id)
    }

    override suspend fun approvePendingTransaction(
        pendingId: String,
        categoryId: String,
        customTitle: String?,
        linkedOriginalId: String?
    ): AppResult<String> {
        val pendingEntity = pendingTransactionDao.getById(pendingId)
        if (pendingEntity == null) {
            if (creditCardRepository != null && creditCardRepository.getPendingById(pendingId) != null) {
                val res = creditCardRepository.approvePendingTransaction(pendingId, categoryId, customTitle)
                if (res is AppResult.Success) {
                    reminderStateRepository.checkAndUpdateReminderState()
                }
                return res
            }
            return AppResult.Error(IllegalArgumentException("Pending transaction not found: $pendingId"))
        }

        // Atomically set status PENDING -> APPROVED
        val updatedRows = pendingTransactionDao.updateStatusAtomic(
            id = pendingId,
            fromStatus = PendingStatus.PENDING,
            toStatus = PendingStatus.APPROVED
        )

        if (updatedRows == 0) {
            return AppResult.Error(IllegalStateException("Already approved or handled"))
        }

        val txId = UUID.randomUUID().toString()
        val title = customTitle?.ifBlank { null }
            ?: pendingEntity.merchant
            ?: pendingEntity.eventType.name

        val mappedType = when (pendingEntity.eventType) {
            EventType.CREDIT -> TransactionType.INCOME
            EventType.CC_REPAYMENT -> TransactionType.INCOME
            EventType.DEBIT -> TransactionType.EXPENSE
            EventType.REFUND -> TransactionType.INCOME
            EventType.REVERSAL -> TransactionType.INCOME
            EventType.OWN_TRANSFER -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }

        val source = when (pendingEntity.eventType) {
            EventType.REFUND -> TransactionSource.REFUND
            EventType.REVERSAL -> TransactionSource.REVERSAL
            EventType.CC_REPAYMENT -> TransactionSource.CC_REPAYMENT
            else -> TransactionSource.NOTIFICATION
        }

        val transactionEntity = TransactionEntity(
            id = txId,
            amountPaise = pendingEntity.amountPaise,
            type = mappedType,
            categoryId = categoryId,
            title = title,
            merchant = pendingEntity.merchant,
            occurredAt = pendingEntity.occurredAt,
            zoneId = ZoneId.systemDefault().id,
            accountId = pendingEntity.accountId,
            source = source,
            fromPendingId = pendingId,
            paymentMode = pendingEntity.paymentMode,
            reportedBalancePaise = pendingEntity.reportedBalancePaise
        )

        transactionDao.insert(transactionEntity)

        if (pendingEntity.accountId == AccountIds.CREDIT_CARD) {
            calibrateCreditCardAfterApprovalIfSynced(pendingEntity.occurredAt)
        } else {
            calibrateBalanceAfterApprovalIfSynced(pendingEntity.occurredAt)
        }

        // Attempt linking if refund or reversal
        if (pendingEntity.eventType == EventType.REFUND || pendingEntity.eventType == EventType.REVERSAL) {
            val originalTx = if (linkedOriginalId != null) {
                transactionDao.getById(linkedOriginalId)
            } else {
                findOriginalCandidate(pendingEntity)
            }

            if (originalTx != null) {
                val linkKind = if (pendingEntity.eventType == EventType.REFUND) LinkKind.REFUND else LinkKind.REVERSAL
                val link = TransactionLinkEntity(
                    id = UUID.randomUUID().toString(),
                    originalId = originalTx.id,
                    relatedId = txId,
                    kind = linkKind,
                    amountPaise = pendingEntity.amountPaise
                )
                transactionLinkDao.insert(link)
            }
        }

        reminderStateRepository.checkAndUpdateReminderState()

        return AppResult.Success(txId)
    }

    override suspend fun editAndApprovePendingTransaction(
        pendingId: String,
        categoryId: String,
        title: String,
        amountPaise: Long,
        type: TransactionType,
        linkedOriginalId: String?
    ): AppResult<String> {
        val pendingEntity = pendingTransactionDao.getById(pendingId)
        if (pendingEntity == null) {
            if (creditCardRepository != null && creditCardRepository.getPendingById(pendingId) != null) {
                val res = creditCardRepository.editAndApprovePendingTransaction(
                    pendingId = pendingId,
                    categoryId = categoryId,
                    title = title,
                    amountPaise = amountPaise,
                    type = type
                )
                if (res is AppResult.Success) {
                    reminderStateRepository.checkAndUpdateReminderState()
                }
                return res
            }
            return AppResult.Error(IllegalArgumentException("Pending transaction not found: $pendingId"))
        }

        val updatedRows = pendingTransactionDao.updateStatusAtomic(
            id = pendingId,
            fromStatus = PendingStatus.PENDING,
            toStatus = PendingStatus.APPROVED
        )

        if (updatedRows == 0) {
            return AppResult.Error(IllegalStateException("Already approved or handled"))
        }

        val txId = UUID.randomUUID().toString()
        val source = when (pendingEntity.eventType) {
            EventType.REFUND -> TransactionSource.REFUND
            EventType.REVERSAL -> TransactionSource.REVERSAL
            EventType.CC_REPAYMENT -> TransactionSource.CC_REPAYMENT
            else -> TransactionSource.NOTIFICATION
        }

        val transactionEntity = TransactionEntity(
            id = txId,
            amountPaise = amountPaise,
            type = type,
            categoryId = categoryId,
            title = title.ifBlank { pendingEntity.merchant ?: "Transaction" },
            merchant = pendingEntity.merchant,
            occurredAt = pendingEntity.occurredAt,
            zoneId = ZoneId.systemDefault().id,
            accountId = pendingEntity.accountId,
            source = source,
            fromPendingId = pendingId,
            paymentMode = pendingEntity.paymentMode,
            reportedBalancePaise = pendingEntity.reportedBalancePaise
        )

        transactionDao.insert(transactionEntity)

        if (pendingEntity.accountId == AccountIds.CREDIT_CARD) {
            calibrateCreditCardAfterApprovalIfSynced(pendingEntity.occurredAt)
        } else {
            calibrateBalanceAfterApprovalIfSynced(pendingEntity.occurredAt)
        }

        // Attempt linking if refund or reversal
        if (pendingEntity.eventType == EventType.REFUND || pendingEntity.eventType == EventType.REVERSAL) {
            val originalTx = if (linkedOriginalId != null) {
                transactionDao.getById(linkedOriginalId)
            } else {
                findOriginalCandidate(pendingEntity)
            }

            if (originalTx != null) {
                val linkKind = if (pendingEntity.eventType == EventType.REFUND) LinkKind.REFUND else LinkKind.REVERSAL
                val link = TransactionLinkEntity(
                    id = UUID.randomUUID().toString(),
                    originalId = originalTx.id,
                    relatedId = txId,
                    kind = linkKind,
                    amountPaise = amountPaise
                )
                transactionLinkDao.insert(link)
            }
        }

        reminderStateRepository.checkAndUpdateReminderState()

        return AppResult.Success(txId)
    }

    override suspend fun rejectPendingTransaction(pendingId: String): AppResult<Unit> {
        if (pendingTransactionDao.getById(pendingId) == null && creditCardRepository != null) {
            val res = creditCardRepository.rejectPendingTransaction(pendingId)
            if (res is AppResult.Success) {
                reminderStateRepository.checkAndUpdateReminderState()
            }
            return res
        }

        val updatedRows = pendingTransactionDao.updateStatusAtomic(
            id = pendingId,
            fromStatus = PendingStatus.PENDING,
            toStatus = PendingStatus.REJECTED
        )

        if (updatedRows == 0) {
            return AppResult.Error(IllegalStateException("Failed to reject or already handled"))
        }

        reminderStateRepository.checkAndUpdateReminderState()
        return AppResult.Success(Unit)
    }

    override suspend fun purgeZeroAmountPendingItems(): Int {
        val count = pendingTransactionDao.deleteZeroAmountPending()
        if (count > 0) {
            reminderStateRepository.checkAndUpdateReminderState()
        }
        return count
    }

    override suspend fun getLinkCandidates(pendingId: String): List<Transaction> {
        val pendingEntity = pendingTransactionDao.getById(pendingId) ?: return emptyList()
        if (pendingEntity.eventType != EventType.REFUND && pendingEntity.eventType != EventType.REVERSAL) {
            return emptyList()
        }

        val windowStart = pendingEntity.occurredAt - 30L * 24 * 60 * 60 * 1000
        val windowEnd = pendingEntity.occurredAt
        val candidates = transactionDao.getCandidatesForLinking(windowStart, windowEnd)

        val merchant = pendingEntity.merchant
        return candidates.filter { candidate ->
            val amountMatches = if (pendingEntity.eventType == EventType.REVERSAL) {
                candidate.amountPaise == pendingEntity.amountPaise
            } else {
                candidate.amountPaise >= pendingEntity.amountPaise
            }

            val candMerchant = candidate.merchant
            val merchantMatches = if (!merchant.isNullOrBlank() && !candMerchant.isNullOrBlank()) {
                candMerchant.equals(merchant, ignoreCase = true) ||
                candMerchant.contains(merchant, ignoreCase = true) ||
                merchant.contains(candMerchant, ignoreCase = true)
            } else false

            amountMatches && merchantMatches
        }.map { it.toDomain() }
    }

    private suspend fun findOriginalCandidate(
        pendingEntity: PendingTransactionEntity
    ): TransactionEntity? {
        val refId = pendingEntity.refId
        if (!refId.isNullOrBlank()) {
            val matchingPending = pendingTransactionDao.findByRefId(refId)
                .firstOrNull { it.id != pendingEntity.id && it.status == PendingStatus.APPROVED }
            if (matchingPending != null) {
                val originalTx = transactionDao.getByFromPendingId(matchingPending.id)
                if (originalTx != null && originalTx.deletedAt == null) {
                    return originalTx
                }
            }
        }

        val windowStart = pendingEntity.occurredAt - 30L * 24 * 60 * 60 * 1000
        val windowEnd = pendingEntity.occurredAt
        val candidates = transactionDao.getCandidatesForLinking(windowStart, windowEnd)

        val merchant = pendingEntity.merchant
        val filtered = candidates.filter { candidate ->
            val amountMatches = if (pendingEntity.eventType == EventType.REVERSAL) {
                candidate.amountPaise == pendingEntity.amountPaise
            } else {
                candidate.amountPaise >= pendingEntity.amountPaise
            }

            val candMerchant = candidate.merchant
            val merchantMatches = if (!merchant.isNullOrBlank() && !candMerchant.isNullOrBlank()) {
                candMerchant.equals(merchant, ignoreCase = true) ||
                candMerchant.contains(merchant, ignoreCase = true) ||
                merchant.contains(candMerchant, ignoreCase = true)
            } else false

            amountMatches && merchantMatches
        }

        return if (filtered.size == 1) filtered.first() else null
    }

    override suspend fun saveRawNotification(
        packageName: String,
        title: String?,
        text: String,
        timestampMillis: Long
    ): String? {
        val cleanTitle = title?.trim()?.takeIf { it.isNotEmpty() }
        val storedPayload = if (cleanTitle != null && !text.startsWith(cleanTitle, ignoreCase = true)) {
            "$cleanTitle\n$text"
        } else {
            text
        }
        val contentHash = computeHash("$packageName\u0000${cleanTitle.orEmpty()}\u0000$text")
        val existing = rawEventDao.getByContentHash(contentHash)
        if (existing != null && kotlin.math.abs(timestampMillis - existing.postTime) <= 120_000L) {
            return if (existing.status != RawEventStatus.DONE) existing.id else null
        }

        val rawId = UUID.randomUUID().toString()
        val rawEventEntity = RawEventEntity(
            id = rawId,
            packageName = packageName,
            postTime = timestampMillis,
            textEncrypted = storedPayload,
            contentHash = contentHash,
            status = RawEventStatus.NEW,
            attempts = 0
        )
        val inserted = rawEventDao.insertIgnore(rawEventEntity)
        return if (inserted != -1L) rawId else null
    }

    override suspend fun getUnprocessedRawEventIds(): List<String> {
        return rawEventDao.getUnprocessed().map { it.id }
    }

    override suspend fun processRawEvent(rawEventId: String): AppResult<String?> {
        val rawEvent = rawEventDao.getById(rawEventId)
            ?: return AppResult.Error(IllegalArgumentException("Raw event not found: $rawEventId"))

        if (rawEvent.status == RawEventStatus.DONE) {
            return AppResult.Success(null)
        }

        rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.PROCESSING)

        return try {
            val activeBankIds = accountRepository?.getEnabledBankIdsSync()
            val customRules = accountRepository?.getCustomBankRulesSync() ?: emptyList()
            val payload = rawEvent.textEncrypted
            val newlineIdx = payload.indexOf('\n')
            val extractedTitle = if (newlineIdx > 0) payload.substring(0, newlineIdx) else null
            val extractedBody = if (newlineIdx > 0) payload.substring(newlineIdx + 1) else payload

            val parsed = ParserEngine.parse(
                packageName = rawEvent.packageName,
                title = extractedTitle,
                text = extractedBody,
                timestampMillis = rawEvent.postTime,
                activeBankIds = activeBankIds,
                customRules = customRules
            )

            // FAILED handling: auto-drop pending debit matching refId or 5-min candidate per FT-603 / FT-502
            if (parsed.type == EventType.FAILED) {
                val refId = parsed.refId
                val matchingPending = if (!refId.isNullOrBlank()) {
                    pendingTransactionDao.findByRefId(refId)
                        .firstOrNull { it.status == PendingStatus.PENDING }
                } else {
                    pendingTransactionDao.getPendingSync().firstOrNull { candidate ->
                        val candMerchant = candidate.merchant
                        candidate.status == PendingStatus.PENDING &&
                        candidate.direction == TransactionType.EXPENSE &&
                        (parsed.amountPaise <= 0L || candidate.amountPaise == parsed.amountPaise) &&
                        kotlin.math.abs(candidate.occurredAt - parsed.occurredAt) <= com.example.expenseauto.parser.DeduplicationEngine.FIVE_MINUTES_MILLIS &&
                        (!candMerchant.isNullOrBlank() && candMerchant.equals(parsed.merchant, ignoreCase = true) ||
                         candidate.accountHint == parsed.accountHint)
                    }
                }

                if (matchingPending != null) {
                    val updated = pendingTransactionDao.updateStatusAtomic(
                        id = matchingPending.id,
                        fromStatus = PendingStatus.PENDING,
                        toStatus = PendingStatus.REJECTED
                    )
                    if (updated > 0) {
                        val failureExcerpt = "[Failed Payment] ${parsed.rawTextSafeExcerpt}".take(200)
                        pendingTransactionDao.update(
                            matchingPending.copy(
                                status = PendingStatus.REJECTED,
                                evidenceJson = failureExcerpt
                            )
                        )
                        reminderStateRepository.checkAndUpdateReminderState()
                    }
                } else if (parsed.isCreditCard && creditCardRepository != null) {
                    if (creditCardRepository.rejectMatchingFailedEvent(parsed)) {
                        reminderStateRepository.checkAndUpdateReminderState()
                    }
                }

                rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.DONE)
                return AppResult.Success(null)
            }

            // Record reported available bank balance whenever a valid bank/debit notification carries one
            if (parsed.type != EventType.UNKNOWN && !parsed.isCreditCard && parsed.availableBalancePaise != null) {
                accountRepository?.updateReportedBankBalance(
                    balancePaise = parsed.availableBalancePaise!!,
                    accountHint = parsed.accountHint,
                    updatedAtMillis = parsed.occurredAt
                )
            }

            // Record reported available credit limit whenever a valid credit card notification carries one
            if (parsed.type != EventType.UNKNOWN && parsed.availableCreditLimitPaise != null) {
                accountRepository?.updateReportedCreditLimit(
                    availableLimitPaise = parsed.availableCreditLimitPaise!!,
                    accountHint = parsed.accountHint,
                    updatedAtMillis = parsed.occurredAt
                )
            }

            // Standalone balance/limit alerts calibrate the ledger balance directly without creating a transaction
            if (parsed.type == EventType.BALANCE_ALERT) {
                if (parsed.isCreditCard) {
                    val reportedLimit = parsed.availableCreditLimitPaise
                    val snapshot = accountRepository?.getCreditCardSnapshotSync()
                    val totalLimit = snapshot?.totalLimitPaise
                    if (reportedLimit != null && totalLimit != null &&
                        (snapshot.availableLimitPaise == null || parsed.occurredAt >= snapshot.updatedAtMillis)
                    ) {
                        val targetOutstanding = maxOf(0L, totalLimit - reportedLimit)
                        val netDue = computeCurrentApprovedCreditCardNetDue()
                        accountRepository?.calibrateCreditCardDue(targetOutstanding, netDue)
                    }
                } else {
                    val reportedBalance = parsed.availableBalancePaise
                    if (reportedBalance != null) {
                        val snapshot = accountRepository?.getLatestBankBalanceSync()
                        if (snapshot == null || parsed.occurredAt >= snapshot.updatedAtMillis) {
                            val cashflow = computeCurrentApprovedCashflow()
                            accountRepository?.calibrateOpeningBalance(reportedBalance, cashflow)
                        }
                    }
                }
                rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.DONE)
                return AppResult.Success(null)
            }

            // UNKNOWN or ZERO-AMOUNT events do NOT create financial records per FR-2
            if (parsed.route == NotificationRoute.IGNORE || parsed.type == EventType.UNKNOWN || parsed.amountPaise <= 0L) {
                rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.DONE)
                return AppResult.Success(null)
            }

            val fingerprint = FingerprintGenerator.computeFingerprint(
                refId = parsed.refId,
                accountHint = parsed.accountHint,
                eventType = parsed.type,
                amountPaise = parsed.amountPaise,
                merchant = parsed.merchant,
                timestampMillis = rawEvent.postTime
            )

            val parsedMerchant = parsed.merchant
            val learnedCat = if (!parsedMerchant.isNullOrBlank()) {
                transactionDao.getLearnedCategoryForMerchant(parsedMerchant)
            } else null

            val suggestedCategory = learnedCat ?: com.example.expenseauto.parser.SmartCategorizer.suggestCategory(
                merchant = parsedMerchant,
                rawText = rawEvent.textEncrypted,
                eventType = parsed.type
            )

            // Load Balancer: route Credit Card notifications directly into the dedicated CreditCardDatabase
            if (parsed.route == NotificationRoute.CREDIT_CARD_DB && creditCardRepository != null) {
                val ccPendingId = creditCardRepository.enqueueParsedEvent(
                    parsed = parsed,
                    fingerprint = fingerprint,
                    evidence = parsed.rawTextSafeExcerpt,
                    suggestedCategoryId = suggestedCategory
                )
                rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.DONE)
                if (ccPendingId != null) {
                    reminderStateRepository.checkAndUpdateReminderState()
                }
                return AppResult.Success(ccPendingId)
            }

            val direction = when (parsed.type) {
                EventType.CREDIT -> TransactionType.INCOME
                EventType.CC_REPAYMENT -> TransactionType.INCOME
                EventType.DEBIT -> TransactionType.EXPENSE
                EventType.REFUND -> TransactionType.INCOME
                EventType.REVERSAL -> TransactionType.INCOME
                EventType.OWN_TRANSFER -> TransactionType.TRANSFER
                else -> TransactionType.EXPENSE
            }

            val resolvedAccountId = if (parsed.isCreditCard) AccountIds.CREDIT_CARD else AccountIds.PRIMARY_BANK

            val existing = pendingTransactionDao.findByFingerprint(fingerprint)
            if (existing != null) {
                rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.DONE)
                return AppResult.Success(null)
            }

            // Weak match & merge evaluation across 5-minute window (FT-602)
            val recentPending = pendingTransactionDao.getPendingSync().filter {
                kotlin.math.abs(it.occurredAt - parsed.occurredAt) <= com.example.expenseauto.parser.DeduplicationEngine.FIVE_MINUTES_MILLIS
            }

            var isPossibleDuplicate = false

            for (candidate in recentPending) {
                val matchResult = com.example.expenseauto.parser.DeduplicationEngine.evaluateMatch(parsed, candidate.toDomain())
                if (matchResult == com.example.expenseauto.parser.DedupMatchResult.MERGE) {
                    val enrichedRefId = candidate.refId ?: parsed.refId
                    val enrichedMerchant = candidate.merchant ?: parsed.merchant
                    val enrichedEvidence = "${candidate.evidenceJson} | ${parsed.rawTextSafeExcerpt}".take(200)

                    pendingTransactionDao.update(
                        candidate.copy(
                            refId = enrichedRefId,
                            merchant = enrichedMerchant,
                            reportedBalancePaise = parsed.availableBalancePaise ?: candidate.reportedBalancePaise,
                            evidenceJson = enrichedEvidence
                        )
                    )
                    rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.DONE)
                    return AppResult.Success(candidate.id)
                } else if (matchResult == com.example.expenseauto.parser.DedupMatchResult.POSSIBLE_DUPLICATE) {
                    isPossibleDuplicate = true
                }
            }

            val pendingId = UUID.randomUUID().toString()
            val evidence = if (isPossibleDuplicate) {
                "[Possible Duplicate] ${parsed.rawTextSafeExcerpt}"
            } else {
                parsed.rawTextSafeExcerpt
            }

            val isTransfer = parsed.type == EventType.OWN_TRANSFER

            val pendingEntity = PendingTransactionEntity(
                id = pendingId,
                fingerprint = fingerprint,
                refId = parsed.refId,
                amountPaise = parsed.amountPaise,
                direction = direction,
                eventType = parsed.type,
                merchant = parsed.merchant,
                accountHint = parsed.accountHint,
                occurredAt = parsed.occurredAt,
                categoryId = suggestedCategory,
                confidence = parsed.confidence,
                needsReview = parsed.confidence < 0.85f || isPossibleDuplicate || isTransfer,
                status = PendingStatus.PENDING,
                accountId = resolvedAccountId,
                paymentMode = parsed.paymentMode,
                reportedBalancePaise = parsed.availableBalancePaise,
                evidenceJson = evidence
            )

            val rowId = pendingTransactionDao.insertOrIgnore(pendingEntity)
            rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.DONE)

            if (rowId != -1L) {
                reminderStateRepository.checkAndUpdateReminderState()
                AppResult.Success(pendingId)
            } else {
                AppResult.Success(null)
            }
        } catch (e: Exception) {
            val currentAttempts = rawEvent.attempts + 1
            if (currentAttempts >= 3) {
                rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.FAILED)
            }
            AppResult.Error(e)
        }
    }

    override suspend fun processRawNotification(
        packageName: String,
        title: String?,
        text: String,
        timestampMillis: Long
    ): AppResult<String?> {
        val rawId = saveRawNotification(packageName, title, text, timestampMillis)
            ?: return AppResult.Success(null)
        return processRawEvent(rawId)
    }

    private suspend fun calibrateBalanceAfterApprovalIfSynced(approvedOccurredAtMillis: Long) {
        val repo = accountRepository ?: return
        val snapshot = repo.getLatestBankBalanceSync() ?: return
        if (approvedOccurredAtMillis <= snapshot.updatedAtMillis) {
            val cashflow = computeCurrentApprovedCashflow()
            repo.calibrateOpeningBalance(snapshot.balancePaise, cashflow)
        }
    }

    private suspend fun calibrateCreditCardAfterApprovalIfSynced(approvedOccurredAtMillis: Long) {
        val repo = accountRepository ?: return
        val snapshot = repo.getCreditCardSnapshotSync() ?: return
        val availableLimit = snapshot.availableLimitPaise ?: return
        val totalLimit = snapshot.totalLimitPaise ?: return
        if (approvedOccurredAtMillis <= snapshot.updatedAtMillis) {
            val targetOutstanding = maxOf(0L, totalLimit - availableLimit)
            val netDue = computeCurrentApprovedCreditCardNetDue()
            repo.calibrateCreditCardDue(targetOutstanding, netDue)
        }
    }

    private suspend fun computeCurrentApprovedCashflow(): Long {
        val agg = transactionDao.getPeriodAggregateSync(0L, Long.MAX_VALUE)
        val netExpense = maxOf(0L, agg.grossExpense - agg.linkedRefunds)
        return agg.ordinaryIncome - netExpense + agg.adjustments
    }

    private suspend fun computeCurrentApprovedCreditCardNetDue(): Long {
        val ccTxs = transactionDao.getByPeriodSync(0L, Long.MAX_VALUE)
            .filter { it.accountId == AccountIds.CREDIT_CARD }
        val spent = ccTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val repaidOrRefunded = ccTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
        return spent - repaidOrRefunded
    }

    private fun computeHash(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun PendingTransactionEntity.toDomain() = PendingTransaction(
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
        accountId = accountId,
        paymentMode = paymentMode,
        reportedBalancePaise = reportedBalancePaise
    )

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
}
