package com.arifsdocviewer.desktop.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.arifsdocviewer.desktop.data.DesktopAppearanceMode
import com.arifsdocviewer.desktop.data.DesktopColorTheme

val LocalDesktopMotionEnabled = compositionLocalOf { true }

fun DesktopColorTheme.previewSwatches(dark: Boolean): List<Color> = when (this) {
    DesktopColorTheme.OCEAN_BLUE -> if (dark) listOf(Color(0xFF93C5FD), Color(0xFF3B82F6), Color(0xFF1E3A8A)) else listOf(Color(0xFF1D4ED8), Color(0xFF60A5FA), Color(0xFFDBEAFE))
    DesktopColorTheme.FOREST_GREEN -> if (dark) listOf(Color(0xFF86EFAC), Color(0xFF22C55E), Color(0xFF14532D)) else listOf(Color(0xFF15803D), Color(0xFF4ADE80), Color(0xFFDCFCE7))
    DesktopColorTheme.SUNSET_AMBER -> if (dark) listOf(Color(0xFFFCD34D), Color(0xFFF59E0B), Color(0xFF78350F)) else listOf(Color(0xFFB45309), Color(0xFFFBBF24), Color(0xFFFEF3C7))
    DesktopColorTheme.LAVENDER_MIST -> if (dark) listOf(Color(0xFFD8B4FE), Color(0xFFA855F7), Color(0xFF581C87)) else listOf(Color(0xFF7E22CE), Color(0xFFC084FC), Color(0xFFF3E8FF))
    DesktopColorTheme.CRIMSON_ROSE -> if (dark) listOf(Color(0xFFFDA4AF), Color(0xFFF43F5E), Color(0xFF881337)) else listOf(Color(0xFFBE123C), Color(0xFFFB7185), Color(0xFFFFE4E6))
}

private fun schemeFor(preset: DesktopColorTheme, dark: Boolean, amoled: Boolean): ColorScheme {
    val base = when (preset) {
        DesktopColorTheme.OCEAN_BLUE -> if (dark) {
            darkColorScheme(
                primary = Color(0xFF93C5FD),
                onPrimary = Color(0xFF0A2540),
                primaryContainer = Color(0xFF1E3A8A),
                onPrimaryContainer = Color(0xFFDBEAFE),
                secondary = Color(0xFFA5B4FC),
                secondaryContainer = Color(0xFF312E81),
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF1D4ED8),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDBEAFE),
                onPrimaryContainer = Color(0xFF1E3A8A),
                secondary = Color(0xFF4338CA),
                secondaryContainer = Color(0xFFE0E7FF),
            )
        }
        DesktopColorTheme.FOREST_GREEN -> if (dark) {
            darkColorScheme(
                primary = Color(0xFF86EFAC),
                onPrimary = Color(0xFF052E16),
                primaryContainer = Color(0xFF14532D),
                onPrimaryContainer = Color(0xFFDCFCE7),
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF15803D),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDCFCE7),
                onPrimaryContainer = Color(0xFF14532D),
            )
        }
        DesktopColorTheme.SUNSET_AMBER -> if (dark) {
            darkColorScheme(
                primary = Color(0xFFFCD34D),
                onPrimary = Color(0xFF451A03),
                primaryContainer = Color(0xFF78350F),
                onPrimaryContainer = Color(0xFFFEF3C7),
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFB45309),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFEF3C7),
                onPrimaryContainer = Color(0xFF78350F),
            )
        }
        DesktopColorTheme.LAVENDER_MIST -> if (dark) {
            darkColorScheme(
                primary = Color(0xFFD8B4FE),
                onPrimary = Color(0xFF3B0764),
                primaryContainer = Color(0xFF581C87),
                onPrimaryContainer = Color(0xFFF3E8FF),
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF7E22CE),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFF3E8FF),
                onPrimaryContainer = Color(0xFF581C87),
            )
        }
        DesktopColorTheme.CRIMSON_ROSE -> if (dark) {
            darkColorScheme(
                primary = Color(0xFFFDA4AF),
                onPrimary = Color(0xFF4C0519),
                primaryContainer = Color(0xFF881337),
                onPrimaryContainer = Color(0xFFFFE4E6),
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFBE123C),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFE4E6),
                onPrimaryContainer = Color(0xFF881337),
            )
        }
    }
    return if (amoled && dark) {
        base.copy(background = Color.Black, surface = Color(0xFF0A0A0A))
    } else {
        base
    }
}

@Composable
fun DesktopAppTheme(
    appearanceMode: DesktopAppearanceMode,
    colorTheme: DesktopColorTheme,
    motionEnabled: Boolean,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (appearanceMode) {
        DesktopAppearanceMode.SYSTEM -> systemDark
        DesktopAppearanceMode.LIGHT -> false
        DesktopAppearanceMode.DARK, DesktopAppearanceMode.AMOLED -> true
    }
    val amoled = appearanceMode == DesktopAppearanceMode.AMOLED
    val colors = schemeFor(colorTheme, dark, amoled)

    CompositionLocalProvider(LocalDesktopMotionEnabled provides motionEnabled) {
        MaterialTheme(
            colorScheme = colors,
            typography = Typography(),
            content = content,
        )
    }
}
