package com.fosskit.messages.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.Telephony
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class SmsBackupManager(private val context: Context) {

    suspend fun exportSmsToJson(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val jsonArray = JSONArray()
            val projection = arrayOf(
                Telephony.Sms.ADDRESS,
                Telephony.Sms.BODY,
                Telephony.Sms.DATE,
                Telephony.Sms.TYPE,
                Telephony.Sms.READ
            )

            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} ASC"
            )?.use { cursor ->
                val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                val typeIdx = cursor.getColumnIndex(Telephony.Sms.TYPE)
                val readIdx = cursor.getColumnIndex(Telephony.Sms.READ)

                while (cursor.moveToNext()) {
                    val obj = JSONObject().apply {
                        put("address", if (addressIdx >= 0) cursor.getString(addressIdx).orEmpty() else "")
                        put("body", if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else "")
                        put("date", if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L)
                        put("type", if (typeIdx >= 0) cursor.getInt(typeIdx) else Telephony.Sms.MESSAGE_TYPE_INBOX)
                        put("read", if (readIdx >= 0) cursor.getInt(readIdx) else 1)
                    }
                    jsonArray.put(obj)
                }
            }

            val root = JSONObject().apply {
                put("app", "Fosskit Messages")
                put("version", 1)
                put("exportedAt", System.currentTimeMillis())
                put("count", jsonArray.length())
                put("messages", jsonArray)
            }

            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(root.toString(2).toByteArray(Charsets.UTF_8))
            } ?: error("Could not open output file")

            jsonArray.length()
        }
    }

    suspend fun importSmsFromJson(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            if (!DefaultSmsHelper.isDefaultSmsApp(context)) {
                error("Fosskit Messages must be the default SMS app to restore messages.")
            }

            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: error("Could not read backup file")

            val root = JSONObject(raw)
            val messages = root.getJSONArray("messages")
            var restoredCount = 0

            for (i in 0 until messages.length()) {
                val item = messages.getJSONObject(i)
                val address = item.optString("address", "")
                val body = item.optString("body", "")
                val date = item.optLong("date", 0L)
                val type = item.optInt("type", Telephony.Sms.MESSAGE_TYPE_INBOX)
                val read = item.optInt("read", 1)

                if (address.isBlank() || date <= 0L) continue

                // Skip duplicates (same address + date + type)
                val exists = context.contentResolver.query(
                    Telephony.Sms.CONTENT_URI,
                    arrayOf(Telephony.Sms._ID),
                    "${Telephony.Sms.ADDRESS} = ? AND ${Telephony.Sms.DATE} = ? AND ${Telephony.Sms.TYPE} = ?",
                    arrayOf(address, date.toString(), type.toString()),
                    null
                )?.use { it.count > 0 } ?: false

                if (!exists) {
                    val values = ContentValues().apply {
                        put(Telephony.Sms.ADDRESS, address)
                        put(Telephony.Sms.BODY, body)
                        put(Telephony.Sms.DATE, date)
                        put(Telephony.Sms.TYPE, type)
                        put(Telephony.Sms.READ, read)
                    }
                    val inserted = context.contentResolver.insert(Telephony.Sms.CONTENT_URI, values)
                    if (inserted != null) restoredCount++
                }
            }

            restoredCount
        }
    }
}