package com.smsforwarder

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ForwardLog {
    private const val LOG_KEY = "forward_log_entries"
    private const val PENDING_PREFIX = "pending_forward_"
    private const val MAX_ENTRIES = 300
    private const val CHANNEL_ID = "sms_forward_notifications"

    private val lock = Any()

    fun startPending(
        context: Context,
        batchId: String,
        sender: String,
        destination: String,
        totalParts: Int
    ) {
        val item = JSONObject().apply {
            put("sender", sender)
            put("destination", destination)
            put("total", totalParts)
            put("completed", 0)
            put("failed", 0)
            put("delivered", 0)
            put("deliveryFailed", 0)
            put("sentLogged", false)
            put("created", System.currentTimeMillis())
        }
        prefs(context).edit().putString(PENDING_PREFIX + batchId, item.toString()).commit()
    }

    fun completePart(context: Context, batchId: String, successful: Boolean) {
        synchronized(lock) {
            val p = prefs(context)
            val key = PENDING_PREFIX + batchId
            val raw = p.getString(key, null) ?: return
            val item = try { JSONObject(raw) } catch (_: Exception) {
                p.edit().remove(key).apply()
                return
            }

            val completed = item.optInt("completed") + 1
            val failed = item.optInt("failed") + if (successful) 0 else 1
            item.put("completed", completed)
            item.put("failed", failed)

            if (completed >= item.optInt("total") && !item.optBoolean("sentLogged")) {
                val sentOk = failed == 0
                val timestamp = item.optLong("created", System.currentTimeMillis())
                val sender = item.optString("sender")
                val destination = item.optString("destination")
                appendEntry(context, timestamp, batchId, sender, destination, sentOk, "pending")
                item.put("sentLogged", true)
                showNotification(context, timestamp, sender, destination, sentOk)
            }
            if (item.optBoolean("sentLogged") && item.optInt("deliveryCompleted") >= item.optInt("total") && item.optInt("deliveryCompleted") > 0) {
                val deliveryStatus = if (item.optInt("deliveryFailed") == 0 && item.optInt("delivered") == item.optInt("total")) "delivered" else "failed"
                updateDeliveryStatus(context, batchId, deliveryStatus)
                p.edit().remove(key).commit()
            } else {
                p.edit().putString(key, item.toString()).commit()
            }
        }
    }

    fun completeDeliveryPart(context: Context, batchId: String, delivered: Boolean) {
        synchronized(lock) {
            val p = prefs(context)
            val key = PENDING_PREFIX + batchId
            val raw = p.getString(key, null) ?: return
            val item = try { JSONObject(raw) } catch (_: Exception) {
                p.edit().remove(key).apply()
                return
            }
            val count = item.optInt("deliveryCompleted") + 1
            val deliveredCount = item.optInt("delivered") + if (delivered) 1 else 0
            val failedCount = item.optInt("deliveryFailed") + if (delivered) 0 else 1
            item.put("deliveryCompleted", count)
            item.put("delivered", deliveredCount)
            item.put("deliveryFailed", failedCount)

            if (count >= item.optInt("total") && item.optBoolean("sentLogged")) {
                val status = if (failedCount == 0 && deliveredCount == item.optInt("total")) "delivered" else "failed"
                updateDeliveryStatus(context, batchId, status)
                p.edit().remove(key).commit()
            } else {
                p.edit().putString(key, item.toString()).commit()
            }
        }
    }

    private fun updateDeliveryStatus(context: Context, batchId: String, status: String) {
        val p = prefs(context)
        val old = try { JSONArray(p.getString(LOG_KEY, "[]")) } catch (_: Exception) { JSONArray() }
        val updated = JSONArray()
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            if (item.optString("batchId") == batchId) item.put("deliveryStatus", status)
            updated.put(item)
        }
        p.edit().putString(LOG_KEY, updated.toString()).commit()
    }

    fun cancelPending(context: Context, batchId: String) {
        prefs(context).edit().remove(PENDING_PREFIX + batchId).commit()
    }

    fun recordImmediateFailure(
        context: Context,
        timestamp: Long,
        sender: String,
        destination: String
    ) {
        synchronized(lock) {
            appendEntry(context, timestamp, "", sender, destination, false, "failed")
            showNotification(context, timestamp, sender, destination, false)
        }
    }

    private fun appendEntry(
        context: Context,
        timestamp: Long,
        batchId: String,
        sender: String,
        destination: String,
        successful: Boolean,
        deliveryStatus: String
    ) {
        val p = prefs(context)
        val old = try {
            JSONArray(p.getString(LOG_KEY, "[]"))
        } catch (_: Exception) {
            JSONArray()
        }

        val updated = JSONArray()
        val start = (old.length() - (MAX_ENTRIES - 1)).coerceAtLeast(0)
        for (i in start until old.length()) updated.put(old.getJSONObject(i))

        updated.put(JSONObject().apply {
            put("timestamp", timestamp)
            put("batchId", batchId)
            put("sender", sender)
            put("destination", destination)
            put("success", successful)
            put("deliveryStatus", deliveryStatus)
        })
        p.edit().putString(LOG_KEY, updated.toString()).commit()
    }

    fun getEntries(context: Context): List<String> {
        val array = try {
            JSONArray(prefs(context).getString(LOG_KEY, "[]"))
        } catch (_: Exception) {
            JSONArray()
        }

        val fa = AppStrings.isPersian(context)
        val locale = if (fa) Locale("fa", "IR") else Locale.US
        val formatter = SimpleDateFormat("yyyy/MM/dd  HH:mm:ss", locale)
        val entries = mutableListOf<String>()

        for (i in array.length() - 1 downTo 0) {
            val item = array.optJSONObject(i) ?: continue
            val date = formatter.format(Date(item.optLong("timestamp")))
            val sender = item.optString("sender")
            val destination = item.optString("destination")
            val status = AppStrings.get(
                context,
                if (item.optBoolean("success")) "log_success" else "log_failed"
            )
            val deliveryKey = when (item.optString("deliveryStatus", "pending")) {
                "delivered" -> "log_delivered"
                "failed" -> "log_not_delivered"
                else -> "log_delivery_unknown"
            }
            entries.add(
                "${AppStrings.get(context, "log_time")}: $date\n" +
                    "${AppStrings.get(context, "log_sender")}: $sender\n" +
                    "${AppStrings.get(context, "log_destination")}: $destination\n" +
                    "$status\n${AppStrings.get(context, deliveryKey)}"
            )
        }
        return entries
    }

    fun clear(context: Context) {
        prefs(context).edit().remove(LOG_KEY).apply()
    }

    private fun showNotification(
        context: Context,
        timestamp: Long,
        sender: String,
        destination: String,
        successful: Boolean
    ) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    AppStrings.get(context, "notification_title"),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }

        val formatter = SimpleDateFormat(
            "yyyy/MM/dd HH:mm:ss",
            if (AppStrings.isPersian(context)) Locale("fa", "IR") else Locale.US
        )
        val date = formatter.format(Date(timestamp))
        val title = AppStrings.get(
            context,
            if (successful) "notification_title" else "notification_failed"
        )
        val text = if (successful) {
            "${AppStrings.get(context, "notification_success")} $sender " +
                "${AppStrings.get(context, "notification_to")} $destination"
        } else {
            "${AppStrings.get(context, "notification_failed")}: $sender → $destination"
        }
        val detail = "$text\n$date"

        val openIntent = Intent(context, MainActivity::class.java)
        val contentIntent = PendingIntent.getActivity(
            context,
            timestamp.toInt(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(context, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context)
        }

        val notification = builder
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(detail))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        manager.notify(timestamp.toInt(), notification)
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(MainActivity.PREFERENCES_NAME, Context.MODE_PRIVATE)
}
