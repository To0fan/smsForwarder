package com.smsforwarder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.Activity

class SmsSentReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SMS_SENT) return
        val batchId = intent.getStringExtra(EXTRA_BATCH_ID) ?: return
        ForwardLog.completePart(
            context,
            batchId,
            resultCode == Activity.RESULT_OK
        )
    }

    companion object {
        const val ACTION_SMS_SENT = "com.smsforwarder.toofan.ACTION_SMS_SENT"
        const val EXTRA_BATCH_ID = "batch_id"
    }
}
