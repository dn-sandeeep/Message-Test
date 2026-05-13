package com.sandeep.messageread.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val amount: Double,
    val type: String,          // "CREDIT" or "DEBIT"
    val bankName: String,
    val accountInfo: String,
    val description: String,
    val rawSmsBody: String,
    val senderAddress: String,
    val timestamp: Long
)
