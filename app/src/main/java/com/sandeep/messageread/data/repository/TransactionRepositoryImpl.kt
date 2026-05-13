package com.sandeep.messageread.data.repository

import com.sandeep.messageread.data.local.TransactionDao
import com.sandeep.messageread.data.local.TransactionEntity
import com.sandeep.messageread.domain.model.Transaction
import com.sandeep.messageread.domain.model.TransactionType
import com.sandeep.messageread.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val dao: TransactionDao
) : TransactionRepository {

    override fun getAllTransactions(): Flow<List<Transaction>> {
        return dao.getAllTransactions().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getTotalCredit(): Flow<Double> = dao.getTotalCredit()

    override fun getTotalDebit(): Flow<Double> = dao.getTotalDebit()

    override suspend fun insertTransaction(transaction: Transaction) {
        dao.insert(transaction.toEntity())
    }

    override suspend fun deleteTransaction(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun clearAll() {
        dao.clearAll()
    }

    // — Mappers —

    private fun TransactionEntity.toDomain(): Transaction {
        return Transaction(
            id = id,
            amount = amount,
            type = try { TransactionType.valueOf(type) } catch (_: Exception) { TransactionType.DEBIT },
            bankName = bankName,
            accountInfo = accountInfo,
            description = description,
            rawSmsBody = rawSmsBody,
            senderAddress = senderAddress,
            timestamp = timestamp
        )
    }

    private fun Transaction.toEntity(): TransactionEntity {
        return TransactionEntity(
            id = id,
            amount = amount,
            type = type.name,
            bankName = bankName,
            accountInfo = accountInfo,
            description = description,
            rawSmsBody = rawSmsBody,
            senderAddress = senderAddress,
            timestamp = timestamp
        )
    }
}
