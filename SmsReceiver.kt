package com.smsforwarder

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import android.telephony.SmsManager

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

        if (configuredSender.isBlank() || destination.isBlank()) return

        val receivedMessages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (receivedMessages.isNullOrEmpty()) return

        val actualSender = receivedMessages.firstOrNull()
            ?.originatingAddress
            ?.let(::normalizeNumber)
            ?: return

        // This is an exact digit-for-digit comparison. Enter both numbers
        // in equivalent international/local format in the app settings.
        if (actualSender != configuredSender) return

        val messageBody = receivedMessages.joinToString(separator = "") {
            it.messageBody.orEmpty()
        }

        if (messageBody.isBlank()) return

        try {
            val smsManager = context.getSystemService(SmsManager::class.java)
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
            preferences.edit()
                .putString(
                    MainActivity.KEY_LAST_ERROR,
                    exception.message ?: exception.javaClass.simpleName
                )
                .apply()
        }
    }

    private fun normalizeNumber(number: String): String =
        number.filter(Char::isDigit)
}
