package com.sandeep.messageread.domain.parser

import com.sandeep.messageread.domain.model.Transaction
import com.sandeep.messageread.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parses bank SMS messages to extract transaction details.
 *
 * Handles formats from major Indian banks:
 * - HDFC: "Rs.2,500.00 debited from A/c XX1234 on 13-05-26..."
 * - SBI:  "Your a/c XX5678 credited with Rs.15,000.00..."
 * - ICICI: "INR 999.00 spent on ICICI Card XX9012 at Amazon.in..."
 * - PNB:  "Rs 3,000 debited from your A/c XXXXXX1234 via UPI..."
 */
@Singleton
class BankSmsParser @Inject constructor() {

    /**
     * Determines if an SMS is a bank transaction message.
     */
    fun isBankSms(sender: String, body: String): Boolean {
        val lowerBody = body.lowercase()

        // Check sender pattern: banks typically use short codes like AD-HDFCBK, VM-SBINB
        val isBankSender = sender.length >= 3 &&
                (sender.contains("-") || sender.any { it.isDigit() } || sender.all { it.isUpperCase() })

        // Financial keywords
        val financialKeywords = listOf(
            "debited", "credited", "spent", "paid", "transaction", "txn",
            "vpa", "upi", "bank", "a/c", "acct", "account", "card",
            "withdrawn", "received", "amt", "inr", "rs", "transferred"
        )
        val hasKeywords = financialKeywords.any { lowerBody.contains(it) }

        // Account/card context pattern
        val hasAccountContext = Regex(
            """(?i)(a/c|card|acct|acc|account|ending|ending in)\s*[x*]*\d+"""
        ).containsMatchIn(body)

        // Money pattern
        val hasMoney = AMOUNT_PATTERN.containsMatchIn(body) ||
                Regex("""\d+\.\d{2}""").containsMatchIn(body)

        return (isBankSender || hasKeywords) && (hasAccountContext || hasMoney)
    }

    /**
     * Parses the SMS body and returns a Transaction if successfully parsed.
     * Returns null if parsing fails.
     */
    fun parse(sender: String, body: String, timestamp: Long): Transaction? {
        val amount = extractAmount(body) ?: return null
        val type = detectTransactionType(body) ?: return null
        val bankName = extractBankName(sender)
        val accountInfo = extractAccountInfo(body)
        val description = extractDescription(body)

        return Transaction(
            amount = amount,
            type = type,
            bankName = bankName,
            accountInfo = accountInfo,
            description = description,
            rawSmsBody = body,
            senderAddress = sender,
            timestamp = timestamp
        )
    }

    /**
     * Extracts the transaction amount from the SMS body.
     * Handles formats: Rs.5,000.00 | INR 5000 | Rs 5,000 | ₹5000
     */
    private fun extractAmount(body: String): Double? {
        val match = AMOUNT_PATTERN.find(body) ?: return null
        val amountStr = match.groupValues[2]
            .replace(",", "")
            .trim()
        return amountStr.toDoubleOrNull()
    }

    /**
     * Detects whether the transaction is a CREDIT or DEBIT.
     */
    private fun detectTransactionType(body: String): TransactionType? {
        val lowerBody = body.lowercase()

        val debitKeywords = listOf(
            "debited", "spent", "paid", "withdrawn", "purchase",
            "sent", "transferred to", "debit", "deducted"
        )
        val creditKeywords = listOf(
            "credited", "received", "deposited", "refund",
            "cashback", "credit", "added"
        )

        val isDebit = debitKeywords.any { lowerBody.contains(it) }
        val isCredit = creditKeywords.any { lowerBody.contains(it) }

        return when {
            isDebit && !isCredit -> TransactionType.DEBIT
            isCredit && !isDebit -> TransactionType.CREDIT
            // If both found, check which appears first
            isDebit && isCredit -> {
                val firstDebitIndex = debitKeywords.mapNotNull { kw ->
                    lowerBody.indexOf(kw).takeIf { it >= 0 }
                }.minOrNull() ?: Int.MAX_VALUE
                val firstCreditIndex = creditKeywords.mapNotNull { kw ->
                    lowerBody.indexOf(kw).takeIf { it >= 0 }
                }.minOrNull() ?: Int.MAX_VALUE
                if (firstDebitIndex < firstCreditIndex) TransactionType.DEBIT else TransactionType.CREDIT
            }
            else -> null
        }
    }

    /**
     * Extracts bank name from sender address.
     * Maps known sender codes to readable bank names.
     */
    private fun extractBankName(sender: String): String {
        val upperSender = sender.uppercase()
        return BANK_SENDER_MAP.entries.firstOrNull { (code, _) ->
            upperSender.contains(code)
        }?.value ?: run {
            // Try to clean up sender as fallback
            sender.replace(Regex("""^[A-Z]{2}-"""), "").trim().ifEmpty { "Unknown Bank" }
        }
    }

    /**
     * Extracts account/card number info (last 4 digits).
     */
    private fun extractAccountInfo(body: String): String {
        val accountMatch = Regex(
            """(?i)(?:a/c|account|acct|acc|card|ending(?:\s+in)?)\s*[.:]*\s*[xX*]*(\d{4,})"""
        ).find(body)
        return accountMatch?.let { "XX${it.groupValues[1].takeLast(4)}" } ?: ""
    }

    /**
     * Extracts a brief description (merchant/UPI/reference info).
     */
    private fun extractDescription(body: String): String {
        // Try to extract UPI/VPA info
        val upiMatch = Regex("""(?i)(?:vpa|upi)[:\s-]*([a-zA-Z0-9._@-]+)""").find(body)
        if (upiMatch != null) return upiMatch.groupValues[1]

        // Try to extract "at <merchant>" or "to <merchant>"
        val merchantMatch = Regex("""(?i)(?:at|to|from)\s+([A-Za-z0-9 .]+?)(?:\s+on|\s+ref|\s*\.)""").find(body)
        if (merchantMatch != null) return merchantMatch.groupValues[1].trim()

        // Fallback: extract "Info: ..." pattern
        val infoMatch = Regex("""(?i)(?:info|ref)[:\s]*(.+?)(?:\.|$)""").find(body)
        if (infoMatch != null) return infoMatch.groupValues[1].trim().take(50)

        return ""
    }

    companion object {
        /** Pattern to match amounts like Rs.5,000.00 | INR 5000 | ₹5,000.50 */
        private val AMOUNT_PATTERN = Regex(
            """(?i)(rs\.?|inr|₹)\s*([\d,]+\.?\d*)"""
        )

        /** Maps sender short codes to bank names */
        private val BANK_SENDER_MAP = mapOf(
            "HDFC" to "HDFC Bank",
            "SBIN" to "SBI",
            "SBI" to "SBI",
            "ICICI" to "ICICI Bank",
            "PNB" to "PNB",
            "AXIS" to "Axis Bank",
            "KOTAK" to "Kotak Bank",
            "BOB" to "Bank of Baroda",
            "CANARA" to "Canara Bank",
            "UNION" to "Union Bank",
            "IDBI" to "IDBI Bank",
            "BOI" to "Bank of India",
            "INDUS" to "IndusInd Bank",
            "PAYTM" to "Paytm",
            "PHONPE" to "PhonePe",
            "GPAY" to "Google Pay",
            "FEDER" to "Federal Bank",
            "YESBNK" to "Yes Bank",
            "IDFCFB" to "IDFC First Bank"
        )
    }
}
