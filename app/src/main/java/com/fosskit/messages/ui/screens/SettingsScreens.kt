package com.fosskit.messages.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fosskit.messages.BuildConfig
import com.fosskit.messages.data.AccentPalette
import com.fosskit.messages.data.AppThemeMode
import com.fosskit.messages.data.DefaultSmsHelper
import com.fosskit.messages.data.PreferencesManager
import com.fosskit.messages.data.SmsBackupManager
import com.fosskit.messages.receiver.NotificationHelper
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScaffold(
    title: String,
    onBack: () -> Unit,
    content: @Composable () -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(title, fontWeight = FontWeight.SemiBold) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            content()
        }
    }
}

@Composable
private fun SettingsCategoryRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(title, fontWeight = FontWeight.Medium) },
        supportingContent = {
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
        },
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        trailingContent = {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenMessaging: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenAbout: () -> Unit
) {
    SettingsScaffold(title = "Settings", onBack = onBack) {
        SettingsCategoryRow(
            icon = Icons.Outlined.Palette,
            title = "Appearance",
            subtitle = "Theme mode and accent palette",
            onClick = onOpenAppearance
        )
        SettingsCategoryRow(
            icon = Icons.Outlined.Sms,
            title = "Messaging",
            subtitle = "Default SMS handler and delivery reports",
            onClick = onOpenMessaging
        )
        SettingsCategoryRow(
            icon = Icons.Outlined.Notifications,
            title = "Notifications",
            subtitle = "OTP copy button and alert settings",
            onClick = onOpenNotifications
        )
        SettingsCategoryRow(
            icon = Icons.Outlined.Backup,
            title = "Backup & Restore",
            subtitle = "Export or import SMS history as JSON",
            onClick = onOpenBackup
        )
        SettingsCategoryRow(
            icon = Icons.Outlined.Info,
            title = "About",
            subtitle = "Fosskit Messages v${BuildConfig.VERSION_NAME}",
            onClick = onOpenAbout
        )
    }
}

@Composable
fun AppearanceSettingsScreen(
    preferencesManager: PreferencesManager,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val currentTheme by preferencesManager.themeMode.collectAsStateWithLifecycle(AppThemeMode.OLED)
    val currentAccent by preferencesManager.accentPalette.collectAsStateWithLifecycle(AccentPalette.MONOCHROME)

    SettingsScaffold(title = "Appearance", onBack = onBack) {
        Text(
            text = "Theme",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        AppThemeMode.entries.forEach { mode ->
            ListItem(
                headlineContent = { Text(mode.label) },
                trailingContent = {
                    RadioButton(
                        selected = currentTheme == mode,
                        onClick = { scope.launch { preferencesManager.setThemeMode(mode) } }
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                modifier = Modifier.clickable {
                    scope.launch { preferencesManager.setThemeMode(mode) }
                }
            )
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        Text(
            text = "Accent Palette",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AccentPalette.entries.forEach { palette ->
                val isSelected = currentAccent == palette
                val swatchColor = if (palette == AccentPalette.MONOCHROME && currentTheme == AppThemeMode.LIGHT) {
                    Color(0xFF111111)
                } else {
                    Color(palette.hex)
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { scope.launch { preferencesManager.setAccentPalette(palette) } }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = palette.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun MessagingSettingsScreen(
    preferencesManager: PreferencesManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deliveryReports by preferencesManager.deliveryReports.collectAsStateWithLifecycle(false)
    var isDefault by remember { mutableStateOf(DefaultSmsHelper.isDefaultSmsApp(context)) }

    val defaultSmsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isDefault = DefaultSmsHelper.isDefaultSmsApp(context)
    }

    SettingsScaffold(title = "Messaging", onBack = onBack) {
        ListItem(
            headlineContent = { Text("Default SMS app") },
            supportingContent = {
                Text(
                    text = if (isDefault) "Fosskit Messages is your default SMS app"
                    else "Tap to set Fosskit Messages as default",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            modifier = Modifier.clickable {
                if (!isDefault) {
                    DefaultSmsHelper.createRequestDefaultSmsIntent(context)?.let {
                        defaultSmsLauncher.launch(it)
                    }
                }
            }
        )

        ListItem(
            headlineContent = { Text("SMS delivery reports") },
            supportingContent = {
                Text(
                    text = "Request carrier delivery confirmation when supported",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingContent = {
                Switch(
                    checked = deliveryReports,
                    onCheckedChange = { scope.launch { preferencesManager.setDeliveryReports(it) } }
                )
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
        )
    }
}

@Composable
fun NotificationsSettingsScreen(
    preferencesManager: PreferencesManager,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val autoCopyOtp by preferencesManager.autoCopyOtp.collectAsStateWithLifecycle(true)

    SettingsScaffold(title = "Notifications", onBack = onBack) {
        ListItem(
            headlineContent = { Text("Show OTP copy button") },
            supportingContent = {
                Text(
                    text = "Detect verification codes and add a one-tap Copy action",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingContent = {
                Switch(
                    checked = autoCopyOtp,
                    onCheckedChange = { scope.launch { preferencesManager.setAutoCopyOtp(it) } }
                )
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
        )

        ListItem(
            headlineContent = { Text("System notification settings") },
            supportingContent = {
                Text(
                    text = "Sound, vibration, and lock screen visibility",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingContent = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            modifier = Modifier.clickable {
                val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        putExtra(Settings.EXTRA_CHANNEL_ID, NotificationHelper.CHANNEL_ID)
                    }
                } else {
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                }
                runCatching { context.startActivity(intent) }
            }
        )
    }
}

@Composable
fun BackupRestoreSettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backupManager = remember { SmsBackupManager(context.applicationContext) }

    var isWorking by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isWorking = true
            statusMessage = null
            backupManager.exportSmsToJson(uri)
                .onSuccess { count ->
                    statusMessage = "Exported $count messages successfully."
                    Toast.makeText(context, "Exported $count messages", Toast.LENGTH_SHORT).show()
                }
                .onFailure { err ->
                    statusMessage = "Export failed: ${err.message}"
                }
            isWorking = false
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isWorking = true
            statusMessage = null
            backupManager.importSmsFromJson(uri)
                .onSuccess { count ->
                    statusMessage = "Restored $count new messages."
                    Toast.makeText(context, "Restored $count messages", Toast.LENGTH_SHORT).show()
                }
                .onFailure { err ->
                    statusMessage = "Restore failed: ${err.message}"
                }
            isWorking = false
        }
    }

    SettingsScaffold(title = "Backup & Restore", onBack = onBack) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Your SMS history stays 100% offline. Export a local JSON file to back up your messages or move them to a new device.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = {
                    val dateStamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    exportLauncher.launch("fosskit_messages_backup_$dateStamp.json")
                },
                enabled = !isWorking,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export SMS to JSON")
            }

            OutlinedButton(
                onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                enabled = !isWorking,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Import SMS from JSON")
            }

            if (isWorking) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Processing messages...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            statusMessage?.let { msg ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AboutSettingsScreen(
    onBack: () -> Unit
) {
    val context = LocalContext.current

    SettingsScaffold(title = "About", onBack = onBack) {
        ListItem(
            headlineContent = { Text("Fosskit Messages", fontWeight = FontWeight.SemiBold) },
            supportingContent = { Text("Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})") },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
        )
        ListItem(
            headlineContent = { Text("Privacy") },
            supportingContent = { Text("100% offline. Zero internet permission, zero ads, zero trackers.") },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
        )
        ListItem(
            headlineContent = { Text("License") },
            supportingContent = { Text("GNU General Public License v3.0 (GPL-3.0)") },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background)
        )
        ListItem(
            headlineContent = { Text("Source Code") },
            supportingContent = { Text("github.com/idrisehan/Fosskit-Messages") },
            trailingContent = {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
            modifier = Modifier.clickable {
                val intent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/idrisehan/Fosskit-Messages")
                )
                runCatching { context.startActivity(intent) }
            }
        )
    }
}