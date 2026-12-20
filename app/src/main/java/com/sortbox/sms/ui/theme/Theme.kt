package com.sortbox.sms.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.sortbox.sms.core.model.AppThemeMode
import com.sortbox.sms.core.model.FontScaleOption

private val LightColorScheme = lightColorScheme(
    primary = BrandBlue,
    onPrimary = Color.White,
    primaryContainer = BrandBlueContainer,
    onPrimaryContainer = OnBrandBlueContainer,
    secondary = BrandBlue,
    onSecondary = Color.White,
    secondaryContainer = BrandBlueContainer,
    onSecondaryContainer = BrandBlue,
    tertiary = Color(0xFF00A884),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = Color(0xFFE5EAF2),
    error = SemanticDebitFg
)

private val DarkColorScheme = darkColorScheme(
    primary = BrandBlueLightOnDark,
    onPrimary = Color(0xFF002459),
    primaryContainer = BrandBlueContainerDark,
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = BrandBlueLightOnDark,
    onSecondary = Color(0xFF002459),
    secondaryContainer = BrandBlueContainerDark,
    onSecondaryContainer = Color(0xFFD6E4FF),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF003322),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = Color(0xFF232B39),
    error = Color(0xFFFF8A80)
)

private val AmoledColorScheme = DarkColorScheme.copy(
    background = Color.Black,
    surface = Color(0xFF0A0A0A),
    surfaceVariant = Color(0xFF15171C)
)

@Composable
fun SortBoxTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    useDynamicColors: Boolean = false,
    fontScale: FontScaleOption = FontScaleOption.STANDARD,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
    }

    val colorScheme = when {
        useDynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (isDark) {
                val base = dynamicDarkColorScheme(ctx)
                if (themeMode == AppThemeMode.AMOLED) base.copy(background = Color.Black, surface = Color(0xFF0A0A0A)) else base
            } else {
                dynamicLightColorScheme(ctx)
            }
        }
        themeMode == AppThemeMode.AMOLED -> AmoledColorScheme
        isDark -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildSortBoxTypography(fontScale.scale),
        content = content
    )
}
