package com.smsforwarder

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val batchId = intent.getStringExtra(EXTRA_BATCH_ID) ?: return
        when (intent.action) {
            ACTION_SMS_SENT -> ForwardLog.completePart(
                context,
                batchId,
                resultCode == Activity.RESULT_OK
            )
            ACTION_SMS_DELIVERED -> ForwardLog.completeDeliveryPart(
                context,
                batchId,
                resultCode == Activity.RESULT_OK
            )
        }
    }

    companion object {
        const val ACTION_SMS_SENT = "com.smsforwarder.toofan.ACTION_SMS_SENT"
        const val ACTION_SMS_DELIVERED = "com.smsforwarder.toofan.ACTION_SMS_DELIVERED"
        const val EXTRA_BATCH_ID = "batch_id"
        const val EXTRA_PART_INDEX = "part_index"
    }
}
