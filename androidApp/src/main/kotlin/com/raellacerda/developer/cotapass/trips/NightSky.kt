package com.raellacerda.developer.cotapass.trips

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.cotapass.feature.settings.domain.AppTheme
import com.raellacerda.developer.cotapass.R

private val navy = Color(0xFF1B365D)
private val ink = Color(0xFF162842)
private val sky = Color(0xFFDCE8F7)
private val alert = Color(0xFFE5B8A8)
private val alertInk = Color(0xFF5E2816)
private val light = lightColorScheme(
    primary = navy,
    onPrimary = Color.White,
    background = Color(0xFFF8F6F0),
    onBackground = ink,
    surface = Color(0xFFF8F6F0),
    onSurface = ink,
    surfaceVariant = Color(0xFFEFECE4),
    onSurfaceVariant = Color(0xFF405168),
    primaryContainer = sky,
    onPrimaryContainer = navy,
    error = alertInk,
    errorContainer = alert,
    onErrorContainer = alertInk,
)
private val dark = darkColorScheme(
    primary = sky,
    onPrimary = navy,
    background = Color(0xFF121720),
    onBackground = sky,
    surface = Color(0xFF121720),
    onSurface = sky,
    surfaceVariant = Color(0xFF26354B),
    onSurfaceVariant = sky,
    primaryContainer = sky,
    onPrimaryContainer = ink,
    error = alert,
    errorContainer = alert,
    onErrorContainer = alertInk,
)

private val heading = FontFamily(Font(R.font.fraunces))
private val body = FontFamily(Font(R.font.plus_jakarta_sans))
private val defaults = Typography()
private val typography = Typography(
    headlineLarge = defaults.headlineLarge.copy(fontFamily = heading),
    headlineMedium = defaults.headlineMedium.copy(fontFamily = heading),
    titleLarge = defaults.titleLarge.copy(fontFamily = heading),
    titleMedium = defaults.titleMedium.copy(fontFamily = body, fontWeight = FontWeight.SemiBold),
    bodyLarge = defaults.bodyLarge.copy(fontFamily = body),
    bodyMedium = defaults.bodyMedium.copy(fontFamily = body),
    bodySmall = defaults.bodySmall.copy(fontFamily = body),
    labelLarge = defaults.labelLarge.copy(fontFamily = body, fontWeight = FontWeight.SemiBold),
    labelMedium = defaults.labelMedium.copy(fontFamily = body),
    labelSmall = defaults.labelSmall.copy(fontFamily = body),
)

private val LocalNightSkyDark = staticCompositionLocalOf { false }

@Composable
internal fun isNightSkyDark(theme: AppTheme): Boolean = when (theme) {
    AppTheme.SYSTEM -> isSystemInDarkTheme()
    AppTheme.LIGHT -> false
    AppTheme.DARK -> true
}

@Composable
internal fun NightSkyTheme(darkMode: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalNightSkyDark provides darkMode) {
        MaterialTheme(
            colorScheme = if (darkMode) dark else light,
            typography = typography,
            content = content,
        )
    }
}

@Composable
internal fun tripCardColor(): Color =
    if (LocalNightSkyDark.current) sky else Color(0xFFEFECE4)

internal val tripCardInk = ink
