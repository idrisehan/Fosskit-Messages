package com.fosskit.messages.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.fosskit.messages.PendingThreadLaunch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fosskit.messages.data.PreferencesManager
import android.net.Uri
import com.fosskit.messages.data.SmsRepository
import com.fosskit.messages.ui.screens.AboutSettingsScreen
import com.fosskit.messages.ui.screens.AppearanceSettingsScreen
import com.fosskit.messages.ui.screens.BackupRestoreSettingsScreen
import com.fosskit.messages.ui.screens.InboxScreen
import com.fosskit.messages.ui.screens.MessagingSettingsScreen
import com.fosskit.messages.ui.screens.NewMessageScreen
import com.fosskit.messages.ui.screens.NotificationsSettingsScreen
import com.fosskit.messages.ui.screens.SettingsScreen
import com.fosskit.messages.ui.screens.ThreadScreen

object Routes {
    const val INBOX = "inbox"
    const val ARCHIVED = "archived"
    const val THREAD = "thread/{threadId}?address={address}"
    const val NEW_MESSAGE = "new_message"
    const val SETTINGS = "settings"
    const val SETTINGS_APPEARANCE = "settings/appearance"
    const val SETTINGS_MESSAGING = "settings/messaging"
    const val SETTINGS_NOTIFICATIONS = "settings/notifications"
    const val SETTINGS_BACKUP = "settings/backup"
    const val SETTINGS_ABOUT = "settings/about"

    fun thread(threadId: Long, address: String = "") =
        "thread/$threadId?address=${Uri.encode(address)}"
}

@Composable
fun FosskitNavHost(
    preferencesManager: PreferencesManager,
    pendingLaunch: PendingThreadLaunch? = null,
    onPendingLaunchConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val repository = remember { SmsRepository(context.applicationContext) }
    val navController = rememberNavController()

    LaunchedEffect(pendingLaunch) {
        pendingLaunch?.let { launch ->
            navController.navigate(Routes.thread(launch.threadId, launch.address)) {
                launchSingleTop = true
            }
            onPendingLaunchConsumed()
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.INBOX,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable(Routes.INBOX) {
            InboxScreen(
                repository = repository,
                preferencesManager = preferencesManager,
                showArchived = false,
                onOpenThread = { threadId -> navController.navigate(Routes.thread(threadId)) },
                onNewMessage = { navController.navigate(Routes.NEW_MESSAGE) },
                onOpenArchived = { navController.navigate(Routes.ARCHIVED) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.ARCHIVED) {
            InboxScreen(
                repository = repository,
                preferencesManager = preferencesManager,
                showArchived = true,
                onBack = { navController.popBackStack() },
                onOpenThread = { threadId -> navController.navigate(Routes.thread(threadId)) },
                onNewMessage = { navController.navigate(Routes.NEW_MESSAGE) },
                onOpenArchived = {},
                onOpenSettings = {}
            )
        }

        composable(
            route = Routes.THREAD,
            arguments = listOf(
                navArgument("threadId") { type = NavType.LongType },
                navArgument("address") {
                    type = NavType.StringType
                    defaultValue = ""
                }
            )
        ) { backStackEntry ->
            val threadId = backStackEntry.arguments?.getLong("threadId") ?: -1L
            val address = backStackEntry.arguments?.getString("address").orEmpty()
            ThreadScreen(
                threadId = threadId,
                initialAddress = address,
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.NEW_MESSAGE) {
            NewMessageScreen(
                repository = repository,
                onBack = { navController.popBackStack() },
                onStartConversation = { threadId, address ->
                    navController.navigate(Routes.thread(threadId, address)) {
                        popUpTo(Routes.NEW_MESSAGE) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenAppearance = { navController.navigate(Routes.SETTINGS_APPEARANCE) },
                onOpenMessaging = { navController.navigate(Routes.SETTINGS_MESSAGING) },
                onOpenNotifications = { navController.navigate(Routes.SETTINGS_NOTIFICATIONS) },
                onOpenBackup = { navController.navigate(Routes.SETTINGS_BACKUP) },
                onOpenAbout = { navController.navigate(Routes.SETTINGS_ABOUT) }
            )
        }

        composable(Routes.SETTINGS_APPEARANCE) {
            AppearanceSettingsScreen(
                preferencesManager = preferencesManager,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_MESSAGING) {
            MessagingSettingsScreen(
                preferencesManager = preferencesManager,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_NOTIFICATIONS) {
            NotificationsSettingsScreen(
                preferencesManager = preferencesManager,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_BACKUP) {
            BackupRestoreSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS_ABOUT) {
            AboutSettingsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InboxPlaceholderScreen(
    onOpenSettings: () -> Unit,
    onNewMessage: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Messages") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Settings"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewMessage,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(imageVector = Icons.Outlined.Edit, contentDescription = "New message")
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Fosskit Messages — Batch 1 Ready",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimplePlaceholderScreen(
    title: String,
    onBack: () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentAlignment = Alignment.Center
        ) {
            Text(text = title, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}