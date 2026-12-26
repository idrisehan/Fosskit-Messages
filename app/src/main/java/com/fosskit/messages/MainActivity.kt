package com.fosskit.messages

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Telephony
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fosskit.messages.data.AccentPalette
import com.fosskit.messages.data.AppThemeMode
import com.fosskit.messages.data.PreferencesManager
import com.fosskit.messages.receiver.NotificationHelper
import com.fosskit.messages.ui.navigation.FosskitNavHost
import com.fosskit.messages.ui.theme.FosskitMessagesTheme

data class PendingThreadLaunch(
    val threadId: Long,
    val address: String
)

class MainActivity : ComponentActivity() {

    private lateinit var preferencesManager: PreferencesManager
    private var pendingLaunch by mutableStateOf<PendingThreadLaunch?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        preferencesManager = PreferencesManager(applicationContext)
        NotificationHelper.ensureChannel(applicationContext)
        handleLaunchIntent(intent)

        setContent {
            val themeMode by preferencesManager.themeMode.collectAsStateWithLifecycle(
                initialValue = AppThemeMode.OLED
            )
            val accentPalette by preferencesManager.accentPalette.collectAsStateWithLifecycle(
                initialValue = AccentPalette.MONOCHROME
            )

            val isLight = themeMode == AppThemeMode.LIGHT
            LaunchedEffect(isLight) {
                val barStyle = if (isLight) {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                } else {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }

            FosskitMessagesTheme(
                themeMode = themeMode,
                accentPalette = accentPalette
            ) {
                FosskitNavHost(
                    preferencesManager = preferencesManager,
                    pendingLaunch = pendingLaunch,
                    onPendingLaunchConsumed = { pendingLaunch = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return

        // Case 1: Tapped an incoming SMS notification
        val notifThreadId = intent.getLongExtra(NotificationHelper.EXTRA_THREAD_ID, -1L)
        val notifAddress = intent.getStringExtra(NotificationHelper.EXTRA_ADDRESS).orEmpty()
        if (notifThreadId > 0L || notifAddress.isNotBlank()) {
            pendingLaunch = PendingThreadLaunch(notifThreadId, notifAddress)
            return
        }

        // Case 2: Opened via sms:/smsto: link (e.g., from Fosskit Contacts or Phone)
        val data = intent.data
        if (data != null && data.scheme in listOf("sms", "smsto", "mms", "mmsto")) {
            val address = data.schemeSpecificPart.orEmpty().substringBefore("?").trim()
            if (address.isNotBlank()) {
                val threadId = runCatching {
                    Telephony.Threads.getOrCreateThreadId(applicationContext, address)
                }.getOrDefault(-1L)
                pendingLaunch = PendingThreadLaunch(threadId, address)
            }
        }
    }
}