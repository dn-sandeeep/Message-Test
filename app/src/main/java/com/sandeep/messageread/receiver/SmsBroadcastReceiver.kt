package com.sandeep.messageread.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.sandeep.messageread.domain.parser.BankSmsParser
import com.sandeep.messageread.domain.repository.TransactionRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * BroadcastReceiver that listens for incoming SMS messages,
 * filters for bank transaction SMS, parses them, and saves to the database.
 */
@AndroidEntryPoint
class SmsBroadcastReceiver : BroadcastReceiver() {

    @Inject
    lateinit var parser: BankSmsParser

    @Inject
    lateinit var repository: TransactionRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        Log.d(TAG, "SMS received broadcast triggered")

        val pendingResult = goAsync()
        scope.launch {
            try {
                val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
                for (message in messages) {
                    val body = message.messageBody ?: continue
                    val sender = message.displayOriginatingAddress ?: ""
                    val timestamp = message.timestampMillis

                    Log.d(TAG, "SMS from: $sender | Body: $body")

                    if (parser.isBankSms(sender, body)) {
                        Log.d(TAG, "✅ Bank SMS detected! Parsing...")
                        val transaction = parser.parse(sender, body, timestamp)
                        if (transaction != null) {
                            repository.insertTransaction(transaction)
                            Log.d(TAG, "💾 Transaction saved: ${transaction.type} ₹${transaction.amount}")
                        } else {
                            Log.w(TAG, "⚠️ Could not parse transaction from SMS")
                        }
                    } else {
                        Log.d(TAG, "❌ Not a bank SMS, skipping")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error processing SMS", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SmsBroadcastReceiver"
    }
}
