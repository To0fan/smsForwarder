package com.smsforwarder

import android.Manifest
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
            ?.let(::normalizeNumber)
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

        val actualSender = receivedMessages.firstOrNull()
            ?.originatingAddress
            ?.let(::normalizeNumber)
            ?: return

        // Exact sender comparison
        if (actualSender != configuredSender) return

        val messageBody = receivedMessages.joinToString(separator = "") {
            it.messageBody.orEmpty()
        }

        if (messageBody.isBlank()) return

        // Create a unique fingerprint for this received SMS
        val messageTimestamp = receivedMessages.joinToString("-") {
            it.timestampMillis.toString()
        }

        val fingerprint = createFingerprint(
            actualSender,
            messageTimestamp,
            messageBody
        )

        // Stop if this SMS has already been forwarded
        if (!registerMessage(preferences, fingerprint)) return

        try {
            // Always use the subscription explicitly selected by the user.
            // Never fall back to the device's default SIM.
            val smsManager = SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
            val parts = smsManager.divideMessage(messageBody)

            if (parts.size <= 1) {
                smsManager.sendTextMessage(
                    destination,
                    null,
                    messageBody,
                    null,
                    null
                )
            } else {
                smsManager.sendMultipartTextMessage(
                    destination,
                    null,
                    parts,
                    null,
                    null
                )
            }

            preferences.edit()
                .remove(MainActivity.KEY_LAST_ERROR)
                .apply()

        } catch (exception: Exception) {

            // Allow retry if sending failed
            synchronized(lock) {
                val stored = preferences.getString(KEY_FORWARDED, "")
                    .orEmpty()
                    .split(",")
                    .filter { it.isNotBlank() }
                    .toMutableList()

                stored.remove(fingerprint)

                preferences.edit()
                    .putString(KEY_FORWARDED, stored.joinToString(","))
                    .commit()
            }

            saveError(
                preferences,
                exception.message ?: exception.javaClass.simpleName
            )
        }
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

            // Keep only the latest 200 message fingerprints
            val updated = stored.takeLast(200)

            return preferences.edit()
                .putString(KEY_FORWARDED, updated.joinToString(","))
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

        return hash.joinToString("") {
            "%02x".format(it)
        }
    }
    
	private fun normalizeNumber(number: String): String {
		val digits = number.filter(Char::isDigit)

		return when {
			digits.startsWith("0098") ->
				digits.removePrefix("0098")

			digits.startsWith("98") ->
				digits.removePrefix("98")
				
			digits.startsWith("+98") ->
				digits.removePrefix("+98")

			digits.startsWith("0") ->
				digits.removePrefix("0")

			else -> digits
		}
	}
    companion object {
        private const val KEY_FORWARDED = "forwarded_sms_fingerprints"
        private val lock = Any()
    }
}
