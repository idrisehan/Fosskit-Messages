package com.fosskit.messages.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class MmsDeliverReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Basic MMS WAP push handler stub required for ROLE_SMS
    }
}