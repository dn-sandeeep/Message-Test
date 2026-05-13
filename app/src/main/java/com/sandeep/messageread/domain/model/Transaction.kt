package com.sandeep.messageread.domain.model

/**
 * Domain model representing a parsed bank transaction from SMS.
 */
data class Transaction(
    val id: Long = 0,
    val amount: Double,
    val type: TransactionType,
    val bankName: String,
    val accountInfo: String,
    val description: String,
    val rawSmsBody: String,
    val senderAddress: String,
    val timestamp: Long
)

enum class TransactionType {
    CREDIT,
    DEBIT
}
