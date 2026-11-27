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
import com.example.expenseauto.core.model.EventType
import com.example.expenseauto.core.model.LinkKind
import com.example.expenseauto.core.model.PendingStatus
import com.example.expenseauto.core.model.PendingTransaction
import com.example.expenseauto.core.model.RawEventStatus
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionSource
import com.example.expenseauto.core.model.TransactionType
import com.example.expenseauto.parser.FingerprintGenerator
import com.example.expenseauto.parser.ParserEngine
import kotlinx.coroutines.flow.Flow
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
    private val timeProvider: TimeProvider = SystemTimeProvider()
) : PendingTransactionRepository {

    override fun observePendingTransactions(): Flow<List<PendingTransaction>> {
        return pendingTransactionDao.observePending().map { list -> list.map { it.toDomain() } }
    }

    override fun countPending(): Flow<Int> {
        return pendingTransactionDao.countPending()
    }

    override suspend fun getPendingById(id: String): PendingTransaction? {
        return pendingTransactionDao.getById(id)?.toDomain()
    }

    override suspend fun approvePendingTransaction(
        pendingId: String,
        categoryId: String,
        customTitle: String?,
        linkedOriginalId: String?
    ): AppResult<String> {
        val pendingEntity = pendingTransactionDao.getById(pendingId)
            ?: return AppResult.Error(IllegalArgumentException("Pending transaction not found: $pendingId"))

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
            EventType.DEBIT -> TransactionType.EXPENSE
            EventType.REFUND -> TransactionType.INCOME
            EventType.REVERSAL -> TransactionType.INCOME
            EventType.OWN_TRANSFER -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }

        val source = when (pendingEntity.eventType) {
            EventType.REFUND -> TransactionSource.REFUND
            EventType.REVERSAL -> TransactionSource.REVERSAL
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
            accountId = "primary_account",
            source = source,
            fromPendingId = pendingId
        )

        transactionDao.insert(transactionEntity)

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
            ?: return AppResult.Error(IllegalArgumentException("Pending transaction not found: $pendingId"))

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
            accountId = "primary_account",
            source = source,
            fromPendingId = pendingId
        )

        transactionDao.insert(transactionEntity)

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
        val contentHash = computeHash("$packageName|${title.orEmpty()}|$text")
        val existing = rawEventDao.getByContentHash(contentHash)
        if (existing != null && kotlin.math.abs(timestampMillis - existing.postTime) <= 120_000L) {
            return if (existing.status != RawEventStatus.DONE) existing.id else null
        }

        val rawId = UUID.randomUUID().toString()
        val rawEventEntity = RawEventEntity(
            id = rawId,
            packageName = packageName,
            postTime = timestampMillis,
            textEncrypted = text,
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
            val parsed = ParserEngine.parse(
                rawEvent.packageName,
                null,
                rawEvent.textEncrypted,
                rawEvent.postTime,
                activeBankIds,
                customRules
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
                }

                rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.DONE)
                return AppResult.Success(null)
            }

            // BALANCE_ALERT, UNKNOWN, or ZERO-AMOUNT events do NOT create financial records per FR-2
            if (parsed.type == EventType.BALANCE_ALERT || parsed.type == EventType.UNKNOWN || parsed.amountPaise <= 0L) {
                rawEventDao.updateStatusAndIncrementAttempt(rawEventId, RawEventStatus.DONE)
                return AppResult.Success(null)
            }

            val direction = when (parsed.type) {
                EventType.CREDIT -> TransactionType.INCOME
                EventType.DEBIT -> TransactionType.EXPENSE
                EventType.REFUND -> TransactionType.INCOME
                EventType.REVERSAL -> TransactionType.INCOME
                EventType.OWN_TRANSFER -> TransactionType.TRANSFER
                else -> TransactionType.EXPENSE
            }

            val fingerprint = FingerprintGenerator.computeFingerprint(
                refId = parsed.refId,
                accountHint = parsed.accountHint,
                eventType = parsed.type,
                amountPaise = parsed.amountPaise,
                merchant = parsed.merchant,
                timestampMillis = rawEvent.postTime
            )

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

            // Smart Auto-Categorization (FT-705):
            // 1. Check user's learned merchant preferences from past approved transactions
            // 2. Fall back to on-device keyword dictionary in SmartCategorizer
            val parsedMerchant = parsed.merchant
            val learnedCat = if (!parsedMerchant.isNullOrBlank()) {
                transactionDao.getLearnedCategoryForMerchant(parsedMerchant)
            } else null

            val suggestedCategory = learnedCat ?: com.example.expenseauto.parser.SmartCategorizer.suggestCategory(
                merchant = parsedMerchant,
                rawText = rawEvent.textEncrypted,
                eventType = parsed.type
            )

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
        evidenceJson = evidenceJson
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
        deletedAt = deletedAt
    )
}
