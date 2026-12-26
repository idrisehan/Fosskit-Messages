package com.fosskit.messages.data

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.annotation.SuppressLint
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Telephony
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withContext

class SmsRepository(private val context: Context) {

    private val contactNameCache = mutableMapOf<String, String>()
    private val bulkContactMap = mutableMapOf<String, String>()
    private var bulkContactsLoaded = false

    @Volatile
    var cachedConversations: List<ConversationThread> = emptyList()
        private set

    fun hasReadSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasReadContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun observeSmsChanges(): Flow<Unit> = callbackFlow {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(Unit)
            }
        }
        context.contentResolver.registerContentObserver(
            Telephony.Sms.CONTENT_URI,
            true,
            observer
        )
        awaitClose {
            context.contentResolver.unregisterContentObserver(observer)
        }
    }

    suspend fun getConversations(
        pinnedIds: Set<Long>,
        archivedIds: Set<Long>
    ): List<ConversationThread> = withContext(Dispatchers.IO) {
        if (!hasReadSmsPermission()) return@withContext emptyList()

        val projection = arrayOf(
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.READ
        )

        val threadMap = LinkedHashMap<Long, MutableThreadBuilder>()

        runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                val threadIdIdx = cursor.getColumnIndex(Telephony.Sms.THREAD_ID)
                val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                val readIdx = cursor.getColumnIndex(Telephony.Sms.READ)

                while (cursor.moveToNext()) {
                    val threadId = if (threadIdIdx >= 0) cursor.getLong(threadIdIdx) else continue
                    if (threadId <= 0L) continue

                    val address = if (addressIdx >= 0) cursor.getString(addressIdx).orEmpty() else ""
                    val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                    val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L
                    val isUnread = if (readIdx >= 0) cursor.getInt(readIdx) == 0 else false

                    val existing = threadMap[threadId]
                    if (existing == null) {
                        threadMap[threadId] = MutableThreadBuilder(
                            threadId = threadId,
                            address = address,
                            snippet = body.replace("\n", " ").trim(),
                            date = date,
                            unreadCount = if (isUnread) 1 else 0,
                            messageCount = 1
                        )
                    } else {
                        existing.messageCount++
                        if (isUnread) existing.unreadCount++
                        if (existing.address.isBlank() && address.isNotBlank()) {
                            existing.address = address
                        }
                    }
                }
            }
        }

        val canReadContacts = hasReadContactsPermission()
        if (canReadContacts) {
            ensureContactsLoaded()
        }

        threadMap.values.map { builder ->
            val displayName = if (canReadContacts && builder.address.isNotBlank()) {
                resolveContactName(builder.address)
            } else {
                builder.address.ifBlank { "Unknown" }
            }

            ConversationThread(
                threadId = builder.threadId,
                address = builder.address,
                displayName = displayName,
                snippet = builder.snippet.ifBlank { "(No text)" },
                date = builder.date,
                unreadCount = builder.unreadCount,
                messageCount = builder.messageCount,
                isPinned = pinnedIds.contains(builder.threadId),
                isArchived = archivedIds.contains(builder.threadId)
            )
        }.sortedWith(
            compareByDescending<ConversationThread> { it.isPinned }
                .thenByDescending { it.date }
        ).also { cachedConversations = it }
    }

    private fun ensureContactsLoaded() {
        if (bulkContactsLoaded) return
        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else continue
                    val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty() else continue
                    if (name.isBlank() || number.isBlank()) continue

                    val digits = number.filter { it.isDigit() }
                    if (digits.isNotEmpty()) {
                        bulkContactMap.putIfAbsent(digits, name)
                        if (digits.length >= 10) {
                            bulkContactMap.putIfAbsent(digits.takeLast(10), name)
                        }
                    }
                }
            }
            bulkContactsLoaded = true
        }
    }

    private fun resolveContactName(address: String): String {
        contactNameCache[address]?.let { return it }

        // Alphanumeric sender IDs (e.g. JT-JIOINF-S, AD-SBIBNK-S) are never in Contacts
        if (address.any { it.isLetter() }) {
            contactNameCache[address] = address
            return address
        }

        ensureContactsLoaded()

        val digits = address.filter { it.isDigit() }
        val resolved = bulkContactMap[digits]
            ?: if (digits.length >= 10) bulkContactMap[digits.takeLast(10)] else null

        val finalName = resolved?.takeIf { it.isNotBlank() } ?: address
        contactNameCache[address] = finalName
        return finalName
    }

    suspend fun markThreadAsRead(threadId: Long): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(Telephony.Sms.READ, 1)
            }
            val updated = context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms.THREAD_ID} = ? AND ${Telephony.Sms.READ} = 0",
                arrayOf(threadId.toString())
            )
            updated > 0
        }.getOrDefault(false)
    }

    suspend fun deleteThread(threadId: Long): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val deleted = context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString())
            )
            deleted > 0
        }.getOrDefault(false)
    }

    suspend fun markAllAsRead(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
            val updated = context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms.READ} = 0",
                null
            )
            updated > 0
        }.getOrDefault(false)
    }

    suspend fun markThreadsAsRead(threadIds: Set<Long>): Boolean = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext false
        runCatching {
            val values = ContentValues().apply { put(Telephony.Sms.READ, 1) }
            val placeholders = threadIds.joinToString(",") { "?" }
            val args = threadIds.map { it.toString() }.toTypedArray()
            val updated = context.contentResolver.update(
                Telephony.Sms.CONTENT_URI,
                values,
                "${Telephony.Sms.THREAD_ID} IN ($placeholders) AND ${Telephony.Sms.READ} = 0",
                args
            )
            updated > 0
        }.getOrDefault(false)
    }

    suspend fun deleteThreads(threadIds: Set<Long>): Boolean = withContext(Dispatchers.IO) {
        if (threadIds.isEmpty()) return@withContext false
        runCatching {
            val placeholders = threadIds.joinToString(",") { "?" }
            val args = threadIds.map { it.toString() }.toTypedArray()
            val deleted = context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms.THREAD_ID} IN ($placeholders)",
                args
            )
            deleted > 0
        }.getOrDefault(false)
    }

    suspend fun deleteMessage(messageId: Long): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val deleted = context.contentResolver.delete(
                Telephony.Sms.CONTENT_URI,
                "${Telephony.Sms._ID} = ?",
                arrayOf(messageId.toString())
            )
            deleted > 0
        }.getOrDefault(false)
    }

    suspend fun getMessagesForThread(threadId: Long): List<SmsMessage> = withContext(Dispatchers.IO) {
        if (!hasReadSmsPermission()) return@withContext emptyList()

        val projection = arrayOf(
            Telephony.Sms._ID,
            Telephony.Sms.THREAD_ID,
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE,
            Telephony.Sms.TYPE,
            Telephony.Sms.READ,
            Telephony.Sms.SUBSCRIPTION_ID
        )

        val messages = mutableListOf<SmsMessage>()

        runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                projection,
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString()),
                "${Telephony.Sms.DATE} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(Telephony.Sms._ID)
                val threadIdx = cursor.getColumnIndex(Telephony.Sms.THREAD_ID)
                val addressIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)
                val typeIdx = cursor.getColumnIndex(Telephony.Sms.TYPE)
                val readIdx = cursor.getColumnIndex(Telephony.Sms.READ)
                val subIdx = cursor.getColumnIndex(Telephony.Sms.SUBSCRIPTION_ID)

                while (cursor.moveToNext()) {
                    messages.add(
                        SmsMessage(
                            id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L,
                            threadId = if (threadIdx >= 0) cursor.getLong(threadIdx) else threadId,
                            address = if (addressIdx >= 0) cursor.getString(addressIdx).orEmpty() else "",
                            body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else "",
                            date = if (dateIdx >= 0) cursor.getLong(dateIdx) else 0L,
                            type = if (typeIdx >= 0) cursor.getInt(typeIdx) else Telephony.Sms.MESSAGE_TYPE_INBOX,
                            read = if (readIdx >= 0) cursor.getInt(readIdx) == 1 else true,
                            subscriptionId = if (subIdx >= 0) cursor.getInt(subIdx) else -1
                        )
                    )
                }
            }
        }

        messages
    }

    suspend fun getThreadHeaderInfo(threadId: Long): Pair<String, String> = withContext(Dispatchers.IO) {
        if (!hasReadSmsPermission()) return@withContext "" to "Unknown"

        var address = ""
        runCatching {
            context.contentResolver.query(
                Telephony.Sms.CONTENT_URI,
                arrayOf(Telephony.Sms.ADDRESS),
                "${Telephony.Sms.THREAD_ID} = ?",
                arrayOf(threadId.toString()),
                "${Telephony.Sms.DATE} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    address = cursor.getString(0).orEmpty()
                }
            }
        }

        val displayName = if (hasReadContactsPermission() && address.isNotBlank()) {
            resolveContactName(address)
        } else {
            address.ifBlank { "Unknown" }
        }

        address to displayName
    }

    suspend fun getContactLookupUri(address: String): Uri? = withContext(Dispatchers.IO) {
        if (!hasReadContactsPermission() || address.isBlank()) return@withContext null
        runCatching {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(address)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup._ID, ContactsContract.PhoneLookup.LOOKUP_KEY),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    val lookupKey = cursor.getString(1)
                    ContactsContract.Contacts.getLookupUri(id, lookupKey)
                } else null
            }
        }.getOrNull()
    }

    @SuppressLint("MissingPermission")
    suspend fun getActiveSims(): List<SimInfo> = withContext(Dispatchers.IO) {
        val hasPhoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPhoneState) return@withContext emptyList()

        runCatching {
            val subManager = context.getSystemService(SubscriptionManager::class.java)
            subManager?.activeSubscriptionInfoList?.map { info ->
                SimInfo(
                    subscriptionId = info.subscriptionId,
                    slotIndex = info.simSlotIndex,
                    displayName = info.displayName?.toString().orEmpty().ifBlank { "SIM ${info.simSlotIndex + 1}" },
                    carrierName = info.carrierName?.toString().orEmpty()
                )
            }?.sortedBy { it.slotIndex } ?: emptyList()
        }.getOrDefault(emptyList())
    }

    suspend fun sendSms(
        address: String,
        body: String,
        subscriptionId: Int = SubscriptionManager.INVALID_SUBSCRIPTION_ID
    ): Boolean = withContext(Dispatchers.IO) {
        if (address.isBlank() || body.isBlank()) return@withContext false

        runCatching {
            val smsManager: SmsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val base = context.getSystemService(SmsManager::class.java)
                if (subscriptionId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                    base.createForSubscriptionId(subscriptionId)
                } else {
                    base
                }
            } else {
                @Suppress("DEPRECATION")
                if (subscriptionId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                    SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
                } else {
                    SmsManager.getDefault()
                }
            }

            val parts = smsManager.divideMessage(body)
            if (parts.size > 1) {
                smsManager.sendMultipartTextMessage(address, null, parts, null, null)
            } else {
                smsManager.sendTextMessage(address, null, body, null, null)
            }

            // Default SMS apps must write sent messages to the SMS ContentProvider
            if (DefaultSmsHelper.isDefaultSmsApp(context)) {
                val values = ContentValues().apply {
                    put(Telephony.Sms.ADDRESS, address)
                    put(Telephony.Sms.BODY, body)
                    put(Telephony.Sms.DATE, System.currentTimeMillis())
                    put(Telephony.Sms.READ, 1)
                    put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_SENT)
                    if (subscriptionId != SubscriptionManager.INVALID_SUBSCRIPTION_ID) {
                        put(Telephony.Sms.SUBSCRIPTION_ID, subscriptionId)
                    }
                }
                context.contentResolver.insert(Telephony.Sms.Sent.CONTENT_URI, values)
            }
            true
        }.getOrDefault(false)
    }

    suspend fun getOrCreateThreadId(address: String): Long = withContext(Dispatchers.IO) {
        runCatching {
            Telephony.Threads.getOrCreateThreadId(context, address)
        }.getOrDefault(-1L)
    }

    suspend fun getContacts(): List<SimpleContact> = withContext(Dispatchers.IO) {
        if (!hasReadContactsPermission()) return@withContext emptyList()

        val contacts = mutableListOf<SimpleContact>()
        val seenNumbers = mutableSetOf<String>()

        runCatching {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone._ID,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER
                ),
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val number = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
                    val normalized = number.replace(Regex("[^0-9+]"), "")

                    if (number.isNotBlank() && seenNumbers.add(normalized)) {
                        contacts.add(
                            SimpleContact(
                                id = id,
                                name = name.ifBlank { number },
                                phoneNumber = number
                            )
                        )
                    }
                }
            }
        }

        contacts
    }

    private class MutableThreadBuilder(
        val threadId: Long,
        var address: String,
        val snippet: String,
        val date: Long,
        var unreadCount: Int,
        var messageCount: Int
    )
}