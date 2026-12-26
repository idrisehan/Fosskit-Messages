package com.fosskit.messages.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.fosskit.messages.data.AccentPalette
import com.fosskit.messages.data.AppThemeMode

private fun buildColorScheme(
    themeMode: AppThemeMode,
    accent: AccentPalette
): ColorScheme {
    val isLight = themeMode == AppThemeMode.LIGHT
    val isMonochrome = accent == AccentPalette.MONOCHROME

    val primaryColor = when {
        isMonochrome && isLight -> Color(0xFF111111)
        isMonochrome && !isLight -> Color(0xFFFFFFFF)
        else -> Color(accent.hex)
    }

    val onPrimaryColor = when {
        isMonochrome && isLight -> Color(0xFFFFFFFF)
        isMonochrome && !isLight -> Color(0xFF000000)
        else -> Color(0xFFFFFFFF)
    }

    val secondaryContainerColor = when {
        isLight && isMonochrome -> Color(0xFFE5E5E5)
        isLight -> primaryColor.copy(alpha = 0.14f)
        themeMode == AppThemeMode.OLED && isMonochrome -> Color(0xFF1A1A1A)
        themeMode == AppThemeMode.DARK && isMonochrome -> Color(0xFF2C2C2C)
        else -> primaryColor.copy(alpha = 0.20f)
    }

    val onSecondaryContainerColor = when {
        isLight && isMonochrome -> Color(0xFF111111)
        isLight -> primaryColor
        isMonochrome -> Color(0xFFFFFFFF)
        else -> primaryColor
    }

    return when (themeMode) {
        AppThemeMode.OLED -> darkColorScheme(
            primary = primaryColor,
            onPrimary = onPrimaryColor,
            primaryContainer = secondaryContainerColor,
            onPrimaryContainer = onSecondaryContainerColor,
            secondary = primaryColor,
            onSecondary = onPrimaryColor,
            secondaryContainer = secondaryContainerColor,
            onSecondaryContainer = onSecondaryContainerColor,
            background = Color(0xFF000000),
            onBackground = Color(0xFFFFFFFF),
            surface = Color(0xFF000000),
            onSurface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFF121212),
            onSurfaceVariant = Color(0xFFA3A3A3),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF0A0A0A),
            surfaceContainer = Color(0xFF121212),
            surfaceContainerHigh = Color(0xFF1A1A1A),
            surfaceContainerHighest = Color(0xFF242424),
            outline = Color(0xFF2A2A2A),
            outlineVariant = Color(0xFF1C1C1C),
            error = Color(0xFFEF4444),
            onError = Color(0xFFFFFFFF)
        )

        AppThemeMode.DARK -> darkColorScheme(
            primary = primaryColor,
            onPrimary = onPrimaryColor,
            primaryContainer = secondaryContainerColor,
            onPrimaryContainer = onSecondaryContainerColor,
            secondary = primaryColor,
            onSecondary = onPrimaryColor,
            secondaryContainer = secondaryContainerColor,
            onSecondaryContainer = onSecondaryContainerColor,
            background = Color(0xFF1E1E1E),
            onBackground = Color(0xFFF5F5F5),
            surface = Color(0xFF1E1E1E),
            onSurface = Color(0xFFF5F5F5),
            surfaceVariant = Color(0xFF2A2A2A),
            onSurfaceVariant = Color(0xFFB0B0B0),
            surfaceContainerLowest = Color(0xFF181818),
            surfaceContainerLow = Color(0xFF222222),
            surfaceContainer = Color(0xFF282828),
            surfaceContainerHigh = Color(0xFF303030),
            surfaceContainerHighest = Color(0xFF383838),
            outline = Color(0xFF404040),
            outlineVariant = Color(0xFF2E2E2E),
            error = Color(0xFFEF4444),
            onError = Color(0xFFFFFFFF)
        )

        AppThemeMode.LIGHT -> lightColorScheme(
            primary = primaryColor,
            onPrimary = onPrimaryColor,
            primaryContainer = secondaryContainerColor,
            onPrimaryContainer = onSecondaryContainerColor,
            secondary = primaryColor,
            onSecondary = onPrimaryColor,
            secondaryContainer = secondaryContainerColor,
            onSecondaryContainer = onSecondaryContainerColor,
            background = Color(0xFFFFFFFF),
            onBackground = Color(0xFF111111),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF111111),
            surfaceVariant = Color(0xFFF2F2F2),
            onSurfaceVariant = Color(0xFF5C5C5C),
            surfaceContainerLowest = Color(0xFFFFFFFF),
            surfaceContainerLow = Color(0xFFF8F8F8),
            surfaceContainer = Color(0xFFF2F2F2),
            surfaceContainerHigh = Color(0xFFEBEBEB),
            surfaceContainerHighest = Color(0xFFE0E0E0),
            outline = Color(0xFFD4D4D4),
            outlineVariant = Color(0xFFE6E6E6),
            error = Color(0xFFDC2626),
            onError = Color(0xFFFFFFFF)
        )
    }
}

@Composable
fun FosskitMessagesTheme(
    themeMode: AppThemeMode,
    accentPalette: AccentPalette,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = buildColorScheme(themeMode, accentPalette),
        content = content
    )
}