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

        val preferences = context.getSharedPreferences(
            MainActivity.PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )

        if (!preferences.getBoolean(MainActivity.KEY_ENABLED, false)) return

        if (context.checkSelfPermission(Manifest.permission.SEND_SMS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val configuredSender = preferences.getString(MainActivity.KEY_SENDER, "")
            ?.let(SmsAddress::normalize)
            .orEmpty()

        val destination = preferences.getString(MainActivity.KEY_DESTINATION, "")
            .orEmpty()
            .trim()

        val subscriptionId = preferences.getInt(
            MainActivity.KEY_SIM_SUBSCRIPTION_ID,
            MainActivity.INVALID_SUBSCRIPTION_ID
        )

        if (configuredSender.isBlank() || destination.isBlank()) return

        if (subscriptionId < 0) {
            saveError(preferences, "No valid SIM is selected.")
            return
        }

        val receivedMessages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (receivedMessages.isNullOrEmpty()) return

        val rawSender = receivedMessages.firstOrNull()?.originatingAddress ?: return
        val actualSender = SmsAddress.normalize(rawSender)

        if (actualSender != configuredSender) return

        val originalBody = receivedMessages.joinToString(separator = "") {
            it.messageBody.orEmpty()
        }
        if (originalBody.isBlank()) return

        val messageTimestamp = receivedMessages.joinToString("-") {
            it.timestampMillis.toString()
        }

        val fingerprint = createFingerprint(
            actualSender,
            messageTimestamp,
            originalBody
        )

        // Prevent Android from forwarding the same received SMS more than once.
        if (!registerMessage(preferences, fingerprint)) return

        val extraText = preferences.getString(MainActivity.KEY_EXTRA_TEXT, "")
            .orEmpty()
            .trim()
        val addExtraText = preferences.getBoolean(
            MainActivity.KEY_EXTRA_TEXT_ENABLED,
            false
        )
        val outgoingBody = if (addExtraText && extraText.isNotBlank()) {
            if (preferences.getBoolean(MainActivity.KEY_EXTRA_TEXT_AT_END, false)) {
                "$originalBody\n$extraText"
            } else {
                "$extraText\n$originalBody"
            }
        } else {
            originalBody
        }

        val createdAt = System.currentTimeMillis()
        val batchId = "${createdAt}_${fingerprint.take(16)}"

        try {
            // Use only the SIM selected in the app. Never fall back to the default SIM.
            val smsManager = SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
            val parts = smsManager.divideMessage(outgoingBody)

            ForwardLog.startPending(
                context,
                batchId,
                rawSender,
                destination,
                parts.size
            )

            if (parts.size <= 1) {
                val sentIntent = createCallbackPendingIntent(context, batchId, 0, false)
                val deliveryIntent = createCallbackPendingIntent(context, batchId, 0, true)
                smsManager.sendTextMessage(
                    destination,
                    null,
                    outgoingBody,
                    sentIntent,
                    deliveryIntent
                )
            } else {
                val sentIntents = ArrayList<PendingIntent>()
                val deliveryIntents = ArrayList<PendingIntent>()
                for (index in parts.indices) {
                    sentIntents.add(createCallbackPendingIntent(context, batchId, index, false))
                    deliveryIntents.add(createCallbackPendingIntent(context, batchId, index, true))
                }
                smsManager.sendMultipartTextMessage(
                    destination,
                    null,
                    parts,
                    sentIntents,
                    deliveryIntents
                )
            }

            preferences.edit()
                .remove(MainActivity.KEY_LAST_ERROR)
                .apply()

        } catch (exception: Exception) {
            ForwardLog.cancelPending(context, batchId)
            unregisterMessage(preferences, fingerprint)
            ForwardLog.recordImmediateFailure(
                context,
                createdAt,
                rawSender,
                destination
            )
            saveError(
                preferences,
                exception.message ?: exception.javaClass.simpleName
            )
        }
    }

    private fun createCallbackPendingIntent(
        context: Context,
        batchId: String,
        partIndex: Int,
        delivery: Boolean
    ): PendingIntent {
        val callbackIntent = Intent(context, SmsSentReceiver::class.java).apply {
            action = if (delivery) SmsSentReceiver.ACTION_SMS_DELIVERED else SmsSentReceiver.ACTION_SMS_SENT
            putExtra(SmsSentReceiver.EXTRA_BATCH_ID, batchId)
            putExtra(SmsSentReceiver.EXTRA_PART_INDEX, partIndex)
        }
        val requestCode = 31 * batchId.hashCode() + partIndex + if (delivery) 1000000 else 0
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            callbackIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun saveError(
        preferences: android.content.SharedPreferences,
        message: String
    ) {
        preferences.edit()
            .putString(MainActivity.KEY_LAST_ERROR, message)
            .apply()
    }

    private fun registerMessage(
        preferences: android.content.SharedPreferences,
        fingerprint: String
    ): Boolean {
        synchronized(lock) {
            val stored = preferences.getString(KEY_FORWARDED, "")
                .orEmpty()
                .split(",")
                .filter { it.isNotBlank() }
                .toMutableList()

            if (fingerprint in stored) return false

            stored.add(fingerprint)
            val updated = stored.takeLast(200)

            return preferences.edit()
                .putString(KEY_FORWARDED, updated.joinToString(","))
                .commit()
        }
    }

    private fun unregisterMessage(
        preferences: android.content.SharedPreferences,
        fingerprint: String
    ) {
        synchronized(lock) {
            val stored = preferences.getString(KEY_FORWARDED, "")
                .orEmpty()
                .split(",")
                .filter { it.isNotBlank() && it != fingerprint }

            preferences.edit()
                .putString(KEY_FORWARDED, stored.joinToString(","))
                .commit()
        }
    }

    private fun createFingerprint(
        sender: String,
        timestamp: String,
        body: String
    ): String {
        val data = "$sender|$timestamp|$body"
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(data.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val KEY_FORWARDED = "forwarded_sms_fingerprints"
        private val lock = Any()
    }
}
