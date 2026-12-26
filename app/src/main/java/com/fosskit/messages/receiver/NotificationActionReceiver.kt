package com.fosskit.messages.receiver

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import android.widget.Toast
import androidx.core.app.RemoteInput
import com.fosskit.messages.data.DefaultSmsHelper

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val threadId = intent.getLongExtra(NotificationHelper.EXTRA_THREAD_ID, -1L)
        val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, -1)

        when (intent.action) {
            NotificationHelper.ACTION_MARK_READ -> {
                if (threadId > 0L) markThreadAsRead(context, threadId)
                if (notificationId != -1) NotificationHelper.cancelNotification(context, notificationId)
            }

            NotificationHelper.ACTION_COPY_OTP -> {
                val otp = intent.getStringExtra(NotificationHelper.EXTRA_OTP).orEmpty()
                if (otp.isNotBlank()) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("OTP", otp))
                    Toast.makeText(context, "Copied $otp", Toast.LENGTH_SHORT).show()
                }
                if (threadId > 0L) markThreadAsRead(context, threadId)
                if (notificationId != -1) NotificationHelper.cancelNotification(context, notificationId)
            }

            NotificationHelper.ACTION_INLINE_REPLY -> {
                val replyText = RemoteInput.getResultsFromIntent(intent)
                    ?.getCharSequence(NotificationHelper.KEY_TEXT_REPLY)
                    ?.toString()
                    ?.trim()
                    .orEmpty()
                val address = intent.getStringExtra(NotificationHelper.EXTRA_ADDRESS).orEmpty()

                if (replyText.isNotBlank() && address.isNotBlank()) {
                    sendInlineReply(context, address, replyText)
                    if (threadId > 0L) markThreadAsRead(context, threadId)
                }
                if (notificationId != -1) NotificationHelper.cancelNotification(context, notificationId)
            }
        }
    }

    private fun markThreadAsRead(context: Context, threadId: Long) {
        runCatching {
            val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
            context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                arrayOf(threadId.toString())
            )
        }
    }

    private fun sendInlineReply(context: Context, address: String, body: String) {
        runCatching {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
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

            if (DefaultSmsHelper.isDefaultSmsApp(context)) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, address)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, System.currentTimeMillis())
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                }
                context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
            }
        }
    }
}