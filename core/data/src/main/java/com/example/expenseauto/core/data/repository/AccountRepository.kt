package com.example.expenseauto.core.data.repository

import com.example.expenseauto.core.database.dao.AccountDao
import com.example.expenseauto.core.database.entity.AccountEntity
import com.example.expenseauto.core.model.Account
import com.example.expenseauto.core.model.AccountType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface AccountRepository {
    fun observeAccounts(): Flow<List<Account>>
    suspend fun seedDefaultAccountIfNeeded()
    suspend fun getPrimaryAccount(): Account?
    suspend fun updateAccount(account: Account)
    fun observeTotalOpeningBalance(): Flow<Long>
}

class AccountRepositoryImpl(
    private val accountDao: AccountDao
) : AccountRepository {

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
