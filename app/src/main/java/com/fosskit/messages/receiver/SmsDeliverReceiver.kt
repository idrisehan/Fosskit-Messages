package com.fosskit.messages.receiver

import android.content.BroadcastReceiver
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.provider.Telephony
import com.fosskit.messages.data.PreferencesManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class SmsDeliverReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val address = messages.first().originatingAddress.orEmpty()
        if (address.isBlank()) return

        val fullBody = buildString {
            messages.forEach { append(it.messageBody.orEmpty()) }
        }
        val timestamp = messages.first().timestampMillis.takeIf { it > 0L }
            ?: System.currentTimeMillis()
        val subId = intent.getIntExtra("subscription", -1)

        // Default SMS app must insert incoming SMS into Telephony.Sms.Inbox
        runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, fullBody)
                put(Telephony.Sms.DATE, timestamp)
                put(Telephony.Sms.READ, 0)
                put(Telephony.Sms.SEEN, 0)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
                if (subId != -1) {
                    put(Telephony.Sms.SUBSCRIPTION_ID, subId)
                }
            }
            context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
        }

        val threadId = runCatching {
            Telephony.Threads.getOrCreateThreadId(context, address)
        }.getOrDefault(-1L)

        val senderName = resolveContactName(context, address)
        val showOtp = runCatching {
            runBlocking { PreferencesManager(context.applicationContext).autoCopyOtp.first() }
        }.getOrDefault(true)

        NotificationHelper.showIncomingSmsNotification(
            context = context,
            threadId = threadId,
            address = address,
            senderName = senderName,
            body = fullBody,
            showOtpAction = showOtp
        )
    }

    private fun resolveContactName(context: Context, address: String): String {
        return runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(address)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: address
    }
}