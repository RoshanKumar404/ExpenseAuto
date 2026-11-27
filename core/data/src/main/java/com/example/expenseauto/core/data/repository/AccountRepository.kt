package com.example.expenseauto.core.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.expenseauto.core.database.dao.AccountDao
import com.example.expenseauto.core.database.entity.AccountEntity
import com.example.expenseauto.core.model.Account
import com.example.expenseauto.core.model.AccountType
import com.example.expenseauto.parser.BankRule
import com.example.expenseauto.parser.KnownBankRules
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

interface AccountRepository {
    fun observeAccounts(): Flow<List<Account>>
    suspend fun seedDefaultAccountIfNeeded()
    suspend fun getPrimaryAccount(): Account?
    suspend fun updateAccount(account: Account)
    fun observeTotalOpeningBalance(): Flow<Long>

    fun observeEnabledBankIds(): Flow<Set<String>>
    fun getEnabledBankIdsSync(): Set<String>
    suspend fun toggleBankEnabled(bankId: String, isEnabled: Boolean)
    suspend fun setEnabledBankIds(bankIds: Set<String>)

    fun observeCustomBankRules(): Flow<List<BankRule>>
    fun getCustomBankRulesSync(): List<BankRule>
    suspend fun addCustomBank(name: String, senderPattern: String?): BankRule
}

class AccountRepositoryImpl(
    private val accountDao: AccountDao,
    context: Context? = null
) : AccountRepository {

    private val prefs: SharedPreferences? = context?.getSharedPreferences("user_bank_prefs", Context.MODE_PRIVATE)
    private val defaultBankIds = KnownBankRules.ALL_RULES.map { it.id }.toSet()

    private val _customBankRulesFlow = MutableStateFlow(readCustomBankRules())
    private val _enabledBankIdsFlow = MutableStateFlow(readEnabledBanks())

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

    override fun observeEnabledBankIds(): Flow<Set<String>> {
        return _enabledBankIdsFlow.asStateFlow()
    }

    override fun getEnabledBankIdsSync(): Set<String> {
        return _enabledBankIdsFlow.value
    }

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

    override fun observeCustomBankRules(): Flow<List<BankRule>> {
        return _customBankRulesFlow.asStateFlow()
    }

    override fun getCustomBankRulesSync(): List<BankRule> {
        return _customBankRulesFlow.value
    }

    override suspend fun addCustomBank(name: String, senderPattern: String?): BankRule {
        val rule = KnownBankRules.createCustomRule(name, senderPattern)
        val currentRules = _customBankRulesFlow.value.filter { it.id != rule.id } + rule
        saveCustomBankRules(currentRules)

        val currentEnabled = _enabledBankIdsFlow.value.toMutableSet()
        currentEnabled.add(rule.id)
        saveEnabledBanks(currentEnabled)

        return rule
    }

    override fun observeAccounts(): Flow<List<Account>> {
        return accountDao.observeAll().map { list -> list.map { it.toDomain() } }
    }

    override suspend fun seedDefaultAccountIfNeeded() {
        val existing = accountDao.getAllSync()
        if (existing.isEmpty()) {
            val defaultAccount = AccountEntity(
                id = "primary_account",
                name = "Primary Bank Account",
                type = AccountType.BANK,
                openingBalancePaise = 0L,
                hint = "Main"
            )
            accountDao.insert(defaultAccount)
        }
    }

    override suspend fun getPrimaryAccount(): Account? {
        return accountDao.getById("primary_account")?.toDomain()
            ?: accountDao.getAllSync().firstOrNull()?.toDomain()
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
