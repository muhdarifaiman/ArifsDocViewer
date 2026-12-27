package com.arifsdocviewer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.arifsdocviewer.app.data.AppearanceMode
import com.arifsdocviewer.app.data.ColorThemePreset
import com.arifsdocviewer.app.data.DocumentType

private val MinimalTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

private val SlateLight = lightColorScheme(
    primary = Color(0xFF3949AB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDEE2FF),
    onPrimaryContainer = Color(0xFF001258),
    secondary = Color(0xFF565E71),
    secondaryContainer = Color(0xFFDBE2F9),
    background = Color(0xFFFAFBFD),
    surface = Color(0xFFFAFBFD),
)

private val SlateDark = darkColorScheme(
    primary = Color(0xFFBAC3FF),
    onPrimary = Color(0xFF0A1D78),
    primaryContainer = Color(0xFF213191),
    onPrimaryContainer = Color(0xFFDEE2FF),
    secondary = Color(0xFFBFC6DC),
    secondaryContainer = Color(0xFF3F4759),
)

private val SageLight = lightColorScheme(
    primary = Color(0xFF2E6B4E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB2F1CE),
    onPrimaryContainer = Color(0xFF002113),
    secondary = Color(0xFF4E6356),
    secondaryContainer = Color(0xFFD0E8D8),
    background = Color(0xFFF9FBF9),
    surface = Color(0xFFF9FBF9),
)

private val SageDark = darkColorScheme(
    primary = Color(0xFF96D5B3),
    onPrimary = Color(0xFF003824),
    primaryContainer = Color(0xFF135137),
    onPrimaryContainer = Color(0xFFB2F1CE),
    secondary = Color(0xFFB4CCBC),
    secondaryContainer = Color(0xFF374B3F),
)

private val WarmPaperLight = lightColorScheme(
    primary = Color(0xFF7B5836),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC0),
    onPrimaryContainer = Color(0xFF2B1700),
    secondary = Color(0xFF6E5B4B),
    secondaryContainer = Color(0xFFF8DEC9),
    background = Color(0xFFFDF9F3),
    surface = Color(0xFFFDF9F3),
)

private val WarmPaperDark = darkColorScheme(
    primary = Color(0xFFEDBE95),
    onPrimary = Color(0xFF472A0D),
    primaryContainer = Color(0xFF614021),
    onPrimaryContainer = Color(0xFFFFDCC0),
    secondary = Color(0xFFDBC2AE),
    secondaryContainer = Color(0xFF554334),
)

private fun ColorScheme.toAmoledBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A0A),
    surfaceContainer = Color(0xFF121212),
    surfaceContainerHigh = Color(0xFF181818),
)

@Composable
fun ArifsDocViewerTheme(
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    colorTheme: ColorThemePreset = ColorThemePreset.DYNAMIC,
    motionEnabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = when (appearanceMode) {
        AppearanceMode.SYSTEM -> systemDark
        AppearanceMode.LIGHT -> false
        AppearanceMode.DARK, AppearanceMode.AMOLED -> true
    }

    val baseScheme = when (colorTheme) {
        ColorThemePreset.DYNAMIC -> if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        ColorThemePreset.SLATE_INDIGO -> if (useDark) SlateDark else SlateLight
        ColorThemePreset.FOREST_SAGE -> if (useDark) SageDark else SageLight
        ColorThemePreset.WARM_PAPER -> if (useDark) WarmPaperDark else WarmPaperLight
    }

    val finalScheme = if (appearanceMode == AppearanceMode.AMOLED) {
        baseScheme.toAmoledBlack()
    } else {
        baseScheme
    }

    androidx.compose.runtime.CompositionLocalProvider(
        LocalMotionEnabled provides motionEnabled,
    ) {
        MaterialTheme(
            colorScheme = finalScheme,
            typography = MinimalTypography,
            content = content,
        )
    }
}

@Composable
fun ColorThemePreset.previewSwatches(useDark: Boolean): List<Color> {
    val context = LocalContext.current
    val scheme = when (this) {
        ColorThemePreset.DYNAMIC -> if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        ColorThemePreset.SLATE_INDIGO -> if (useDark) SlateDark else SlateLight
        ColorThemePreset.FOREST_SAGE -> if (useDark) SageDark else SageLight
        ColorThemePreset.WARM_PAPER -> if (useDark) WarmPaperDark else WarmPaperLight
    }
    return listOf(scheme.primary, scheme.primaryContainer, scheme.secondary)
}

fun DocumentType.accentColor(): Color = when (this) {
    DocumentType.PDF -> Color(0xFFD32F2F)
    DocumentType.DOCX -> Color(0xFF1976D2)
    DocumentType.XLSX, DocumentType.CSV -> Color(0xFF2E7D32)
    DocumentType.PPTX -> Color(0xFFE65100)
    DocumentType.UNKNOWN -> Color(0xFF546E7A)
}
