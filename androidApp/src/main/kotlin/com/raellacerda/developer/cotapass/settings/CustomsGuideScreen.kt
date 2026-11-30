package com.raellacerda.developer.cotapass.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import com.cotapass.feature.settings.ui.CustomsGuide
import com.raellacerda.developer.cotapass.trips.TripNotice

@Composable
internal fun CustomsGuideScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    var linkError by remember { mutableStateOf(false) }
    Surface {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TextButton(onClick = onBack) { Text("Ajustes") }
            Text("Guia Alfandegário", style = MaterialTheme.typography.headlineMedium)
            Text("Fontes revisadas em ${CustomsGuide.reviewedOn}")
            if (linkError) TripNotice("Não foi possível abrir o link.", isError = true)
            CustomsGuide.sections.forEach { section ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(section.title, style = MaterialTheme.typography.titleLarge)
                    Text(section.body)
                    TextButton(onClick = {
                        linkError = try {
                            uriHandler.openUri(section.sourceUrl)
                            false
                        } catch (_: IllegalArgumentException) {
                            true
                        }
                    }) { Text(section.sourceTitle) }
                }
            }
        }
    }
}
