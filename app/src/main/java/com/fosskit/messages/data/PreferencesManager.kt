package com.fosskit.messages.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fosskit_messages_prefs")

enum class AppThemeMode(val label: String) {
    OLED("Pure Black (OLED)"),
    DARK("Dark"),
    LIGHT("Light")
}

enum class AccentPalette(val label: String, val hex: Long) {
    MONOCHROME("Monochrome", 0xFFFFFFFF),
    OCEAN_BLUE("Ocean Blue", 0xFF3B82F6),
    EMERALD("Emerald", 0xFF10B981),
    VIOLET("Violet", 0xFF8B5CF6),
    AMBER("Amber", 0xFFF59E0B),
    CRIMSON("Crimson", 0xFFEF4444)
}

class PreferencesManager(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val DELIVERY_REPORTS = booleanPreferencesKey("delivery_reports")
        val AUTO_COPY_OTP = booleanPreferencesKey("auto_copy_otp")
        val PINNED_THREADS = stringSetPreferencesKey("pinned_threads")
        val ARCHIVED_THREADS = stringSetPreferencesKey("archived_threads")
    }

    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        runCatching {
            AppThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: AppThemeMode.OLED.name)
        }.getOrDefault(AppThemeMode.OLED)
    }

    val accentPalette: Flow<AccentPalette> = context.dataStore.data.map { prefs ->
        runCatching {
            AccentPalette.valueOf(prefs[Keys.ACCENT_PALETTE] ?: AccentPalette.MONOCHROME.name)
        }.getOrDefault(AccentPalette.MONOCHROME)
    }

    val deliveryReports: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.DELIVERY_REPORTS] ?: false
    }

    val autoCopyOtp: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.AUTO_COPY_OTP] ?: true
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.dataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setDeliveryReports(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DELIVERY_REPORTS] = enabled }
    }

    suspend fun setAutoCopyOtp(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_COPY_OTP] = enabled }
    }

    val pinnedThreadIds: Flow<Set<Long>> = context.dataStore.data.map { prefs ->
        prefs[Keys.PINNED_THREADS]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
    }

    val archivedThreadIds: Flow<Set<Long>> = context.dataStore.data.map { prefs ->
        prefs[Keys.ARCHIVED_THREADS]?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()
    }

    suspend fun togglePinThread(threadId: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.PINNED_THREADS]?.toMutableSet() ?: mutableSetOf()
            val key = threadId.toString()
            if (!current.add(key)) current.remove(key)
            prefs[Keys.PINNED_THREADS] = current
        }
    }

    suspend fun toggleArchiveThread(threadId: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.ARCHIVED_THREADS]?.toMutableSet() ?: mutableSetOf()
            val key = threadId.toString()
            if (!current.add(key)) current.remove(key)
            prefs[Keys.ARCHIVED_THREADS] = current
        }
    }
}