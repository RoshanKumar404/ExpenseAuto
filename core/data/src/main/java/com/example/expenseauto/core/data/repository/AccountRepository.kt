package com.example.expenseauto.core.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.expenseauto.core.database.dao.AccountDao
import com.example.expenseauto.core.database.entity.AccountEntity
import com.example.expenseauto.core.model.Account
import com.example.expenseauto.core.model.AccountIds
import com.example.expenseauto.core.model.AccountType
import com.example.expenseauto.parser.BankRule
import com.example.expenseauto.parser.KnownBankRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

data class BankBalanceSnapshot(
    val balancePaise: Long,
    val accountHint: String?,
    val updatedAtMillis: Long
)

data class CreditCardSnapshot(
    val availableLimitPaise: Long?,
    val totalLimitPaise: Long?,
    val accountHint: String?,
    val updatedAtMillis: Long,
    val repaymentDueDay: Int? = null
)

interface AccountRepository {
    fun observeAccounts(): Flow<List<Account>>
    suspend fun seedDefaultAccountIfNeeded()
    suspend fun getPrimaryAccount(): Account?
    suspend fun getCreditCardAccount(): Account?
    suspend fun updateAccount(account: Account)
    fun observeTotalOpeningBalance(): Flow<Long>

    fun observeEnabledBankIds(): Flow<Set<String>>
    fun getEnabledBankIdsSync(): Set<String>
    suspend fun toggleBankEnabled(bankId: String, isEnabled: Boolean)
    suspend fun setEnabledBankIds(bankIds: Set<String>)

    fun observeCustomBankRules(): Flow<List<BankRule>>
    fun getCustomBankRulesSync(): List<BankRule>
    suspend fun addCustomBank(name: String, senderPattern: String?): BankRule

    fun observeLatestBankBalance(): Flow<BankBalanceSnapshot?>
    fun getLatestBankBalanceSync(): BankBalanceSnapshot?
    suspend fun updateReportedBankBalance(balancePaise: Long, accountHint: String?, updatedAtMillis: Long)
    suspend fun calibrateOpeningBalance(targetBalancePaise: Long, currentApprovedCashflowPaise: Long)

    fun observeCreditCardSnapshot(): Flow<CreditCardSnapshot?>
    fun getCreditCardSnapshotSync(): CreditCardSnapshot?
    suspend fun updateReportedCreditLimit(availableLimitPaise: Long, accountHint: String?, updatedAtMillis: Long)
    suspend fun setCreditCardTotalLimit(totalLimitPaise: Long?)
    suspend fun setCreditCardRepaymentDueDay(dayOfMonth: Int?)
    suspend fun calibrateCreditCardDue(targetOutstandingPaise: Long, currentApprovedNetDuePaise: Long)
}

class AccountRepositoryImpl(
    private val accountDao: AccountDao,
    context: Context? = null
) : AccountRepository {

    private val prefs: SharedPreferences? = context?.getSharedPreferences("user_bank_prefs", Context.MODE_PRIVATE)
    private val defaultBankIds = KnownBankRules.ALL_RULES.map { it.id }.toSet()

    private val _customBankRulesFlow = MutableStateFlow(readCustomBankRules())
    private val _enabledBankIdsFlow = MutableStateFlow(readEnabledBanks())
    private val _latestBankBalanceFlow = MutableStateFlow(readLatestBankBalance())
    private val _creditCardSnapshotFlow = MutableStateFlow(readCreditCardSnapshot())

    private fun readCustomBankRules(): List<BankRule> {
        val rawSet = prefs?.getStringSet("custom_banks_raw", null) ?: emptySet()
        return rawSet.mapNotNull { entry ->
            val parts = entry.split("|")
            val name = parts.getOrNull(0) ?: return@mapNotNull null
            val pattern = parts.getOrNull(1)
            KnownBankRules.createCustomRule(name, pattern)
        }
    }

    private fun saveCustomBankRules(list: List<BankRule>) {
        val rawSet = list.map { "${it.name}|${it.senderPatterns.firstOrNull().orEmpty()}" }.toSet()
        prefs?.edit()?.putStringSet("custom_banks_raw", rawSet)?.apply()
        _customBankRulesFlow.value = list
    }

    private fun readEnabledBanks(): Set<String> {
        val saved = prefs?.getStringSet("enabled_bank_ids", null)
        return saved ?: defaultBankIds
    }

    private fun saveEnabledBanks(bankIds: Set<String>) {
        prefs?.edit()?.putStringSet("enabled_bank_ids", bankIds)?.apply()
        _enabledBankIdsFlow.value = bankIds
    }

    private fun readLatestBankBalance(): BankBalanceSnapshot? {
        val p = prefs ?: return null
        if (!p.contains("latest_bank_balance_paise")) return null
        val balance = p.getLong("latest_bank_balance_paise", 0L)
        val hint = p.getString("latest_bank_balance_hint", null)
        val updatedAt = p.getLong("latest_bank_balance_updated_at", 0L)
        return BankBalanceSnapshot(balance, hint, updatedAt)
    }

    private fun readCreditCardSnapshot(): CreditCardSnapshot? {
        val p = prefs ?: return null
        val hasAvailable = p.contains("cc_available_limit_paise")
        val hasTotal = p.contains("cc_total_limit_paise")
        val hasDueDay = p.contains("cc_repayment_due_day")
        if (!hasAvailable && !hasTotal && !hasDueDay) return null
        val available = if (hasAvailable) p.getLong("cc_available_limit_paise", 0L) else null
        val total = if (hasTotal) p.getLong("cc_total_limit_paise", 0L) else null
        val dueDay = if (hasDueDay) p.getInt("cc_repayment_due_day", 0).takeIf { it in 1..31 } else null
        val hint = p.getString("cc_account_hint", null)
        val updatedAt = p.getLong("cc_updated_at", 0L)
        return CreditCardSnapshot(
            availableLimitPaise = available,
            totalLimitPaise = total,
            accountHint = hint,
            updatedAtMillis = updatedAt,
            repaymentDueDay = dueDay
        )
    }

    override fun observeEnabledBankIds(): Flow<Set<String>> = _enabledBankIdsFlow.asStateFlow()

    override fun getEnabledBankIdsSync(): Set<String> = _enabledBankIdsFlow.value

    override suspend fun toggleBankEnabled(bankId: String, isEnabled: Boolean) {
        val current = _enabledBankIdsFlow.value.toMutableSet()
        if (isEnabled) {
            current.add(bankId)
        } else {
            current.remove(bankId)
        }
        saveEnabledBanks(current)
    }

    override suspend fun setEnabledBankIds(bankIds: Set<String>) {
        saveEnabledBanks(bankIds)
    }

    override fun observeCustomBankRules(): Flow<List<BankRule>> = _customBankRulesFlow.asStateFlow()

    override fun getCustomBankRulesSync(): List<BankRule> = _customBankRulesFlow.value

    override suspend fun addCustomBank(name: String, senderPattern: String?): BankRule {
        val rule = KnownBankRules.createCustomRule(name, senderPattern)
        val currentRules = _customBankRulesFlow.value.filter { it.id != rule.id } + rule
        saveCustomBankRules(currentRules)

        val currentEnabled = _enabledBankIdsFlow.value.toMutableSet()
        currentEnabled.add(rule.id)
        saveEnabledBanks(currentEnabled)

        return rule
    }

    override fun observeLatestBankBalance(): Flow<BankBalanceSnapshot?> = _latestBankBalanceFlow.asStateFlow()

    override fun getLatestBankBalanceSync(): BankBalanceSnapshot? = _latestBankBalanceFlow.value

    override suspend fun updateReportedBankBalance(
        balancePaise: Long,
        accountHint: String?,
        updatedAtMillis: Long
    ) {
        if (balancePaise < 0L) return
        val current = _latestBankBalanceFlow.value
        if (current != null && updatedAtMillis < current.updatedAtMillis) {
            return
        }
        val resolvedHint = accountHint ?: current?.accountHint
        val snapshot = BankBalanceSnapshot(balancePaise, resolvedHint, updatedAtMillis)
        prefs?.edit()
            ?.putLong("latest_bank_balance_paise", balancePaise)
            ?.putString("latest_bank_balance_hint", resolvedHint)
            ?.putLong("latest_bank_balance_updated_at", updatedAtMillis)
            ?.apply()
        _latestBankBalanceFlow.value = snapshot
    }

    override suspend fun calibrateOpeningBalance(
        targetBalancePaise: Long,
        currentApprovedCashflowPaise: Long
    ) {
        seedDefaultAccountIfNeeded()
        val primary = getPrimaryAccount() ?: return
        val newOpening = targetBalancePaise - currentApprovedCashflowPaise
        if (primary.openingBalancePaise != newOpening) {
            updateAccount(primary.copy(openingBalancePaise = newOpening))
        }
    }

    override fun observeCreditCardSnapshot(): Flow<CreditCardSnapshot?> = _creditCardSnapshotFlow.asStateFlow()

    override fun getCreditCardSnapshotSync(): CreditCardSnapshot? = _creditCardSnapshotFlow.value

    override suspend fun updateReportedCreditLimit(
        availableLimitPaise: Long,
        accountHint: String?,
        updatedAtMillis: Long
    ) {
        if (availableLimitPaise < 0L) return
        val current = _creditCardSnapshotFlow.value
        if (current != null && current.availableLimitPaise != null && updatedAtMillis < current.updatedAtMillis) {
            return
        }
        val resolvedHint = accountHint ?: current?.accountHint
        val snapshot = CreditCardSnapshot(
            availableLimitPaise = availableLimitPaise,
            totalLimitPaise = current?.totalLimitPaise,
            accountHint = resolvedHint,
            updatedAtMillis = updatedAtMillis,
            repaymentDueDay = current?.repaymentDueDay
        )
        prefs?.edit()
            ?.putLong("cc_available_limit_paise", availableLimitPaise)
            ?.putString("cc_account_hint", resolvedHint)
            ?.putLong("cc_updated_at", updatedAtMillis)
            ?.apply()
        _creditCardSnapshotFlow.value = snapshot
    }

    override suspend fun setCreditCardTotalLimit(totalLimitPaise: Long?) {
        val current = _creditCardSnapshotFlow.value
        val validLimit = totalLimitPaise?.takeIf { it > 0L }
        val editor = prefs?.edit()
        if (validLimit == null) {
            editor?.remove("cc_total_limit_paise")
        } else {
            editor?.putLong("cc_total_limit_paise", validLimit)
        }
        editor?.apply()

        val available = current?.availableLimitPaise
        val dueDay = current?.repaymentDueDay
        _creditCardSnapshotFlow.value = if (available == null && validLimit == null && dueDay == null) {
            null
        } else {
            CreditCardSnapshot(
                availableLimitPaise = available,
                totalLimitPaise = validLimit,
                accountHint = current?.accountHint,
                updatedAtMillis = current?.updatedAtMillis ?: 0L,
                repaymentDueDay = dueDay
            )
        }
    }

    override suspend fun setCreditCardRepaymentDueDay(dayOfMonth: Int?) {
        val current = _creditCardSnapshotFlow.value
        val validDay = dayOfMonth?.takeIf { it in 1..31 }
        val editor = prefs?.edit()
        if (validDay == null) {
            editor?.remove("cc_repayment_due_day")
        } else {
            editor?.putInt("cc_repayment_due_day", validDay)
        }
        editor?.apply()

        val available = current?.availableLimitPaise
        val total = current?.totalLimitPaise
        _creditCardSnapshotFlow.value = if (available == null && total == null && validDay == null) {
            null
        } else {
            CreditCardSnapshot(
                availableLimitPaise = available,
                totalLimitPaise = total,
                accountHint = current?.accountHint,
                updatedAtMillis = current?.updatedAtMillis ?: 0L,
                repaymentDueDay = validDay
            )
        }
    }

    override suspend fun calibrateCreditCardDue(
        targetOutstandingPaise: Long,
        currentApprovedNetDuePaise: Long
    ) {
        seedDefaultAccountIfNeeded()
        val ccAccount = getCreditCardAccount() ?: return
        val newOpeningDue = targetOutstandingPaise - currentApprovedNetDuePaise
        if (ccAccount.openingBalancePaise != newOpeningDue) {
            updateAccount(ccAccount.copy(openingBalancePaise = newOpeningDue))
        }
    }

    override fun observeAccounts(): Flow<List<Account>> {
        return accountDao.observeAll().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun seedDefaultAccountIfNeeded() {
        val existing = accountDao.getAllSync()
        if (existing.none { it.id == AccountIds.PRIMARY_BANK }) {
            accountDao.insert(
                AccountEntity(
                    id = AccountIds.PRIMARY_BANK,
                    name = "Primary Bank Account",
                    type = AccountType.BANK,
                    openingBalancePaise = 0L,
                    hint = "Main"
                )
            )
        }
        if (existing.none { it.id == AccountIds.CREDIT_CARD }) {
            accountDao.insert(
                AccountEntity(
                    id = AccountIds.CREDIT_CARD,
                    name = "Credit Card",
                    type = AccountType.CREDIT_CARD,
                    openingBalancePaise = 0L,
                    hint = null
                )
            )
        }
    }

    override suspend fun getPrimaryAccount(): Account? {
        return accountDao.getById(AccountIds.PRIMARY_BANK)?.toDomain()
            ?: accountDao.getAllSync().firstOrNull { it.id != AccountIds.CREDIT_CARD }?.toDomain()
    }

    override suspend fun getCreditCardAccount(): Account? {
        return accountDao.getById(AccountIds.CREDIT_CARD)?.toDomain()
    }

    override suspend fun updateAccount(account: Account) {
        accountDao.update(account.toEntity())
    }

    override fun observeTotalOpeningBalance(): Flow<Long> {
        return accountDao.observeTotalOpeningBalance()
    }

    private fun AccountEntity.toDomain() = Account(
        id = id,
        name = name,
        type = type,
        openingBalancePaise = openingBalancePaise,
        hint = hint
    )

    private fun Account.toEntity() = AccountEntity(
        id = id,
        name = name,
        type = type,
        openingBalancePaise = openingBalancePaise,
        hint = hint
    )
}
