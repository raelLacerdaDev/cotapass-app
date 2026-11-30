package com.raellacerda.developer.cotapass.trips

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cotapass.feature.settings.domain.AppTheme
import com.raellacerda.developer.cotapass.R

private val navy = Color(0xFF1B365D)
private val ink = Color(0xFF10233E)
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
    secondaryContainer = Color(0xFFEFECE4),
    onSecondaryContainer = navy,
    primaryContainer = sky,
    onPrimaryContainer = navy,
    error = alertInk,
    errorContainer = alert,
    onErrorContainer = alertInk,
)
private val dark = darkColorScheme(
    primary = Color(0xFF8AB8F0),
    onPrimary = Color(0xFF0D1B2E),
    background = Color(0xFF121720),
    onBackground = Color(0xFFEDF2F8),
    surface = Color(0xFF121720),
    onSurface = Color(0xFFEDF2F8),
    surfaceVariant = Color(0xFF1B2330),
    onSurfaceVariant = Color(0xFFA6B4C8),
    secondaryContainer = Color(0xFF1B2330),
    onSecondaryContainer = Color(0xFF8AB8F0),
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
    headlineMedium = defaults.headlineMedium.copy(fontFamily = heading, fontSize = 26.sp, lineHeight = 29.sp),
    titleLarge = defaults.titleLarge.copy(fontFamily = heading),
    titleMedium = defaults.titleMedium.copy(fontFamily = body, fontWeight = FontWeight.SemiBold),
    bodyLarge = defaults.bodyLarge.copy(fontFamily = body),
    bodyMedium = defaults.bodyMedium.copy(fontFamily = body),
    bodySmall = defaults.bodySmall.copy(fontFamily = body),
    labelLarge = defaults.labelLarge.copy(fontFamily = body, fontWeight = FontWeight.SemiBold),
    labelMedium = defaults.labelMedium.copy(fontFamily = body),
    labelSmall = defaults.labelSmall.copy(fontFamily = body),
)

internal val LocalNightSkyDark = staticCompositionLocalOf { false }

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
    MaterialTheme.colorScheme.surfaceVariant

@Composable
internal fun tripCardInk(): Color = if (LocalNightSkyDark.current) Color(0xFFEDF2F8) else ink

internal data class EditorialColors(
    val navigation: Color,
    val quotaStart: Color,
    val quotaMiddle: Color,
    val quotaEnd: Color,
    val quotaInk: Color,
)

@Composable
internal fun editorialColors(): EditorialColors = if (LocalNightSkyDark.current) {
    EditorialColors(Color(0xFF10151E), Color(0xFF172B47), Color(0xFF15253D), Color(0xFF121D2F), Color(0xFFEDF2F8))
} else {
    EditorialColors(Color(0xFFF4F1E8), sky, Color(0xFFE2ECFA), Color(0xFFE8F0FA), Color(0xFF10233E))
}

@Composable
internal fun nightSkyNavigationColor(): Color = editorialColors().navigation

@Composable
internal fun Modifier.primaryScreenInsets(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))

internal fun Modifier.nightSkyContent(): Modifier =
    wrapContentWidth().widthIn(max = 600.dp).fillMaxWidth().padding(horizontal = 16.dp)

@Composable
internal fun NightSkyPanel(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceVariant,
        contentColor = colors.onSurface,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
internal fun NightSkyDivider() {
    val color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    Canvas(Modifier.fillMaxWidth().padding(horizontal = 4.dp).height(14.dp)) {
        val step = size.width / 10.5f
        val center = size.height / 2
        val amplitude = 5.dp.toPx()
        val wave = Path().apply {
            moveTo(0f, center)
            repeat(10) { index ->
                val start = index * step
                val control = center + if (index % 2 == 0) -amplitude else amplitude
                cubicTo(start + step / 3, control, start + step * 2 / 3, control, start + step, center)
            }
            cubicTo(10.15f * step, center - amplitude / 2, 10.35f * step, center - amplitude / 2, size.width, center)
        }
        drawPath(wave, color, style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
    }
}
