package com.fosskit.messages.data

data class ConversationThread(
    val threadId: Long,
    val address: String,
    val displayName: String,
    val snippet: String,
    val date: Long,
    val unreadCount: Int,
    val messageCount: Int,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false
)

data class SmsMessage(
    val id: Long,
    val threadId: Long,
    val address: String,
    val body: String,
    val date: Long,
    val type: Int,
    val read: Boolean,
    val subscriptionId: Int
)

data class SimInfo(
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String
)

data class SimpleContact(
    val id: Long,
    val name: String,
    val phoneNumber: String
)