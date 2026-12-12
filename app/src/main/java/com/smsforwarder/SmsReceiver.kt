package com.smsforwarder

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import android.telephony.SmsManager
import java.security.MessageDigest

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (context.checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) return

        val preferences = context.getSharedPreferences(MainActivity.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val receivedMessages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (receivedMessages.isNullOrEmpty()) return

        val rawSender = receivedMessages.firstOrNull()?.originatingAddress ?: return
        val actualSender = SmsAddress.normalize(rawSender)
        val originalBody = receivedMessages.joinToString(separator = "") { it.messageBody.orEmpty() }
        if (originalBody.isBlank()) return

        val matchingRule = ForwardRuleStore.get(context).firstOrNull { rule ->
            rule.enabled && SmsAddress.normalize(rule.sender) == actualSender
        } ?: return

        if (matchingRule.destination.isBlank()) return
        if (matchingRule.subscriptionId < 0) {
            saveError(preferences, "No valid SIM is selected for sender ${matchingRule.sender}.")
            return
        }

        val messageTimestamp = receivedMessages.joinToString("-") { it.timestampMillis.toString() }
        val fingerprint = createFingerprint(actualSender, messageTimestamp, originalBody)
        if (!registerMessage(preferences, fingerprint)) return

        val extraText = matchingRule.extraText.trim()
        val outgoingBody = if (matchingRule.addTextEnabled && extraText.isNotBlank()) {
            if (matchingRule.extraTextAtEnd) "$originalBody\n$extraText" else "$extraText\n$originalBody"
        } else originalBody

        val createdAt = System.currentTimeMillis()
        val batchId = "${createdAt}_${fingerprint.take(16)}"
        try {
            // Always use the SIM assigned to this specific rule; never fall back to the default SIM.
            val smsManager = SmsManager.getSmsManagerForSubscriptionId(matchingRule.subscriptionId)
            val parts = smsManager.divideMessage(outgoingBody)
            ForwardLog.startPending(context, batchId, rawSender, matchingRule.destination, parts.size)

            if (parts.size <= 1) {
                smsManager.sendTextMessage(
                    matchingRule.destination, null, outgoingBody,
                    createCallbackPendingIntent(context, batchId, 0, false),
                    createCallbackPendingIntent(context, batchId, 0, true)
                )
            } else {
                val sentIntents = ArrayList<PendingIntent>()
                val deliveryIntents = ArrayList<PendingIntent>()
                for (index in parts.indices) {
                    sentIntents.add(createCallbackPendingIntent(context, batchId, index, false))
                    deliveryIntents.add(createCallbackPendingIntent(context, batchId, index, true))
                }
                smsManager.sendMultipartTextMessage(matchingRule.destination, null, parts, sentIntents, deliveryIntents)
            }
            preferences.edit().remove(MainActivity.KEY_LAST_ERROR).apply()
        } catch (exception: Exception) {
            ForwardLog.cancelPending(context, batchId)
            unregisterMessage(preferences, fingerprint)
            ForwardLog.recordImmediateFailure(context, createdAt, rawSender, matchingRule.destination)
            saveError(preferences, exception.message ?: exception.javaClass.simpleName)
        }
    }

    private fun createCallbackPendingIntent(context: Context, batchId: String, partIndex: Int, delivery: Boolean): PendingIntent {
        val callbackIntent = Intent(context, SmsSentReceiver::class.java).apply {
            action = if (delivery) SmsSentReceiver.ACTION_SMS_DELIVERED else SmsSentReceiver.ACTION_SMS_SENT
            putExtra(SmsSentReceiver.EXTRA_BATCH_ID, batchId)
            putExtra(SmsSentReceiver.EXTRA_PART_INDEX, partIndex)
        }
        val requestCode = 31 * batchId.hashCode() + partIndex + if (delivery) 1000000 else 0
        return PendingIntent.getBroadcast(context, requestCode, callbackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun saveError(preferences: android.content.SharedPreferences, message: String) {
        preferences.edit().putString(MainActivity.KEY_LAST_ERROR, message).apply()
    }

    private fun registerMessage(preferences: android.content.SharedPreferences, fingerprint: String): Boolean {
        synchronized(lock) {
            val stored = preferences.getString(KEY_FORWARDED, "").orEmpty().split(",")
                .filter { it.isNotBlank() }.toMutableList()
            if (fingerprint in stored) return false
            stored.add(fingerprint)
            return preferences.edit().putString(KEY_FORWARDED, stored.takeLast(200).joinToString(",")).commit()
        }
    }

    private fun unregisterMessage(preferences: android.content.SharedPreferences, fingerprint: String) {
        synchronized(lock) {
            val stored = preferences.getString(KEY_FORWARDED, "").orEmpty().split(",")
                .filter { it.isNotBlank() && it != fingerprint }
            preferences.edit().putString(KEY_FORWARDED, stored.joinToString(",")).commit()
        }
    }

    private fun createFingerprint(sender: String, timestamp: String, body: String): String {
        val hash = MessageDigest.getInstance("SHA-256").digest("$sender|$timestamp|$body".toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val KEY_FORWARDED = "forwarded_sms_fingerprints"
        private val lock = Any()
    }
}
