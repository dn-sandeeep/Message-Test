package com.sandeep.messageread.domain.repository

import com.sandeep.messageread.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

/**
 * Repository interface for transaction data operations.
 */
interface TransactionRepository {
    fun getAllTransactions(): Flow<List<Transaction>>
    fun getTotalCredit(): Flow<Double>
    fun getTotalDebit(): Flow<Double>
    suspend fun insertTransaction(transaction: Transaction)
    suspend fun deleteTransaction(id: Long)
    suspend fun clearAll()
}
