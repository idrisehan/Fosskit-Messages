package com.fosskit.messages.ui.screens

import android.Manifest
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MarkChatRead
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fosskit.messages.data.ConversationThread
import com.fosskit.messages.data.DefaultSmsHelper
import com.fosskit.messages.data.PreferencesManager
import com.fosskit.messages.data.SmsRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun InboxScreen(
    repository: SmsRepository,
    preferencesManager: PreferencesManager,
    showArchived: Boolean = false,
    onBack: (() -> Unit)? = null,
    onOpenThread: (Long) -> Unit,
    onNewMessage: () -> Unit,
    onOpenArchived: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    val pinnedIds by preferencesManager.pinnedThreadIds.collectAsStateWithLifecycle(emptySet())
    val archivedIds by preferencesManager.archivedThreadIds.collectAsStateWithLifecycle(emptySet())

    var hasSmsPermission by remember { mutableStateOf(repository.hasReadSmsPermission()) }
    var isDefaultSms by remember { mutableStateOf(DefaultSmsHelper.isDefaultSmsApp(context)) }
    var refreshTrigger by remember { mutableIntStateOf(0) }
    var conversations by remember { mutableStateOf(repository.cachedConversations) }
    var hasLoaded by remember { mutableStateOf(repository.cachedConversations.isNotEmpty()) }
    var searchQuery by remember { mutableStateOf("") }

    var selectedThreadIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val isSelectionMode = selectedThreadIds.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedThreadIds = emptySet()
    }

    // Clear search bar focus automatically when keyboard closes
    val isImeVisible = WindowInsets.isImeVisible
    var wasImeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(isImeVisible) {
        if (wasImeVisible && !isImeVisible) {
            focusManager.clearFocus()
        }
        wasImeVisible = isImeVisible
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasSmsPermission = repository.hasReadSmsPermission()
        refreshTrigger++
    }

    val defaultSmsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultSms = DefaultSmsHelper.isDefaultSmsApp(context)
        hasSmsPermission = repository.hasReadSmsPermission()
        refreshTrigger++
    }

    // Request permissions once Default SMS is set (or if already default)
    LaunchedEffect(isDefaultSms) {
        if (isDefaultSms && !hasSmsPermission) {
            val perms = buildList {
                add(Manifest.permission.READ_SMS)
                add(Manifest.permission.SEND_SMS)
                add(Manifest.permission.RECEIVE_SMS)
                add(Manifest.permission.READ_CONTACTS)
                add(Manifest.permission.READ_PHONE_STATE)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            permissionLauncher.launch(perms.toTypedArray())
        }
    }

    // Observe live SMS ContentProvider changes
    LaunchedEffect(hasSmsPermission) {
        if (hasSmsPermission) {
            repository.observeSmsChanges().collect {
                refreshTrigger++
            }
        }
    }

    // Load conversations whenever data, pins, archives, or permissions change
    LaunchedEffect(hasSmsPermission, pinnedIds, archivedIds, refreshTrigger) {
        if (hasSmsPermission) {
            conversations = repository.getConversations(pinnedIds, archivedIds)
            hasLoaded = true
        }
    }

    val filteredConversations = remember(conversations, searchQuery, showArchived) {
        conversations
            .filter { it.isArchived == showArchived }
            .filter { thread ->
                if (searchQuery.isBlank()) true
                else {
                    thread.displayName.contains(searchQuery, ignoreCase = true) ||
                            thread.address.contains(searchQuery, ignoreCase = true) ||
                            thread.snippet.contains(searchQuery, ignoreCase = true)
                }
            }
    }

    val hasUnread = remember(filteredConversations) {
        filteredConversations.any { it.unreadCount > 0 }
    }

    val needsDefaultGate = !showArchived && !isDefaultSms

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (isSelectionMode) {
                TopAppBar(
                    title = {
                        Text(
                            text = "${selectedThreadIds.size}",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    navigationIcon = {
                        IconButton(onClick = { selectedThreadIds = emptySet() }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Cancel selection")
                        }
                    },
                    actions = {
                        val allSelected = filteredConversations.isNotEmpty() &&
                                selectedThreadIds.size == filteredConversations.size

                        IconButton(
                            onClick = {
                                selectedThreadIds = if (allSelected) {
                                    emptySet()
                                } else {
                                    filteredConversations.map { it.threadId }.toSet()
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.SelectAll, contentDescription = "Select all")
                        }

                        IconButton(
                            onClick = {
                                val ids = selectedThreadIds
                                selectedThreadIds = emptySet()
                                scope.launch {
                                    repository.markThreadsAsRead(ids)
                                    refreshTrigger++
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.MarkChatRead, contentDescription = "Mark as read")
                        }

                        IconButton(
                            onClick = {
                                val ids = selectedThreadIds
                                selectedThreadIds = emptySet()
                                scope.launch {
                                    ids.forEach { preferencesManager.togglePinThread(it) }
                                }
                            }
                        ) {
                            Icon(Icons.Outlined.PushPin, contentDescription = "Pin")
                        }

                        IconButton(
                            onClick = {
                                val ids = selectedThreadIds
                                selectedThreadIds = emptySet()
                                scope.launch {
                                    ids.forEach { preferencesManager.toggleArchiveThread(it) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (showArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                                contentDescription = if (showArchived) "Unarchive" else "Archive"
                            )
                        }

                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = if (showArchived) "Archived" else "Messages",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    ),
                    navigationIcon = {
                        if (showArchived && onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    },
                    actions = {
                        if (!needsDefaultGate) {
                            if (hasUnread) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            repository.markAllAsRead()
                                            refreshTrigger++
                                            Toast.makeText(
                                                context,
                                                "All messages marked as read",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DoneAll,
                                        contentDescription = "Mark all as read"
                                    )
                                }
                            }
                            if (!showArchived && archivedIds.isNotEmpty()) {
                                IconButton(onClick = onOpenArchived) {
                                    Icon(
                                        imageVector = Icons.Outlined.Archive,
                                        contentDescription = "Archived"
                                    )
                                }
                            }
                        }
                        if (!showArchived) {
                            IconButton(onClick = onOpenSettings) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = "Settings"
                                )
                            }
                        }
                    }
                )
            }
        },
        floatingActionButton = {
            if (!showArchived && !needsDefaultGate && !isSelectionMode) {
                FloatingActionButton(
                    onClick = onNewMessage,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "New message"
                    )
                }
            }
        }
    ) { padding ->
        if (needsDefaultGate) {
            // Full-Screen Default SMS App Gate (matches Google Messages & Fosskit Phone)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Sms,
                            contentDescription = null,
                            modifier = Modifier.size(44.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Spacer(modifier = Modifier.height(28.dp))

                    Text(
                        text = "To use Fosskit Messages, make it your default SMS app",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "100% offline. Required to send, receive, and manage your messages.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Button(
                        onClick = {
                            DefaultSmsHelper.createRequestDefaultSmsIntent(context)?.let {
                                defaultSmsLauncher.launch(it)
                            }
                        },
                        shape = RoundedCornerShape(28.dp),
                        contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = "Set default SMS app",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = {
                    Text(
                        text = if (showArchived) "Search archived..." else "Search messages...",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Clear search"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                )
            )

            // Main Content
            when {
                !hasSmsPermission -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "SMS permission is needed to show messages.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = {
                                permissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.READ_SMS,
                                        Manifest.permission.SEND_SMS,
                                        Manifest.permission.RECEIVE_SMS,
                                        Manifest.permission.READ_CONTACTS
                                    )
                                )
                            }) {
                                Text("Grant Permission")
                            }
                        }
                    }
                }

                !hasLoaded -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(strokeWidth = 2.5.dp)
                    }
                }

                filteredConversations.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = when {
                                searchQuery.isNotBlank() -> "No matching conversations"
                                showArchived -> "No archived conversations"
                                else -> "No messages yet"
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 88.dp)
                    ) {
                        items(
                            items = filteredConversations,
                            key = { it.threadId }
                        ) { thread ->
                            val isSelected = selectedThreadIds.contains(thread.threadId)
                            ConversationRow(
                                thread = thread,
                                isSelected = isSelected,
                                onClick = {
                                    if (isSelectionMode) {
                                        selectedThreadIds = if (isSelected) {
                                            selectedThreadIds - thread.threadId
                                        } else {
                                            selectedThreadIds + thread.threadId
                                        }
                                    } else {
                                        onOpenThread(thread.threadId)
                                    }
                                },
                                onLongClick = {
                                    selectedThreadIds = if (isSelected) {
                                        selectedThreadIds - thread.threadId
                                    } else {
                                        selectedThreadIds + thread.threadId
                                    }
                                }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 76.dp, end = 16.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }
        }
    }

    // Bulk Delete Confirmation Dialog
    if (showDeleteDialog) {
        val count = selectedThreadIds.size
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(if (count == 1) "Delete conversation?" else "Delete $count conversations?") },
            text = { Text("All messages in the selected conversation(s) will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val idsToDelete = selectedThreadIds
                        selectedThreadIds = emptySet()
                        showDeleteDialog = false
                        scope.launch {
                            repository.deleteThreads(idsToDelete)
                            refreshTrigger++
                        }
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    thread: ConversationThread,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val isUnread = thread.unreadCount > 0
    val avatarChar = thread.displayName.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() ?: '#'

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh
                else MaterialTheme.colorScheme.background
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar (shows Checkmark when selected)
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isSelected -> MaterialTheme.colorScheme.primary
                        isUnread -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.secondaryContainer
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isSelected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(
                    text = avatarChar.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isUnread) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        // Name & Snippet
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = thread.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (thread.isPinned) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Outlined.PushPin,
                        contentDescription = "Pinned",
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = thread.snippet,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                color = if (isUnread) MaterialTheme.colorScheme.onBackground
                else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Timestamp & Unread Badge
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatThreadTime(thread.date),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal,
                color = if (isUnread) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isUnread) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (thread.unreadCount > 99) "99+" else thread.unreadCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

private fun formatThreadTime(timestamp: Long): String {
    if (timestamp <= 0L) return ""
    val now = Calendar.getInstance()
    val msg = Calendar.getInstance().apply { timeInMillis = timestamp }

    return when {
        now.get(Calendar.YEAR) == msg.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == msg.get(Calendar.DAY_OF_YEAR) -> {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestamp))
        }
        now.get(Calendar.YEAR) == msg.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - msg.get(Calendar.DAY_OF_YEAR) == 1 -> {
            "Yesterday"
        }
        now.get(Calendar.YEAR) == msg.get(Calendar.YEAR) -> {
            SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestamp))
        }
        else -> {
            SimpleDateFormat("MMM d, yy", Locale.getDefault()).format(Date(timestamp))
        }
    }
}