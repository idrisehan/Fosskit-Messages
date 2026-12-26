package com.fosskit.messages.receiver

import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Telephony
import android.telephony.SmsManager
import com.fosskit.messages.data.DefaultSmsHelper

class HeadlessSmsSendService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "android.intent.action.RESPOND_VIA_MESSAGE") {
            val body = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
            val recipients = extractAddress(intent.data)

            if (body.isNotBlank() && recipients.isNotBlank()) {
                sendQuickReply(recipients, body)
            }
        }
        stopSelf(startId)
        return START_NOT_STICKY
    }

    private fun extractAddress(uri: Uri?): String {
        val raw = uri?.schemeSpecificPart.orEmpty()
        return raw.substringBefore("?").trim()
    }

    private fun sendQuickReply(address: String, body: String) {
        runCatching {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }

            val parts = smsManager.divideMessage(body)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(address, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(address, null, body, null, null)
            }

            if (DefaultSmsHelper.isDefaultSmsApp(this)) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, address)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, System.currentTimeMillis())
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                }
                contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
            }
        }
    }
}