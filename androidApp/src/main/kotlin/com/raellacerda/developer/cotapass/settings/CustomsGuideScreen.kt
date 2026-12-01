package com.raellacerda.developer.cotapass.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import com.cotapass.feature.settings.ui.CustomsGuide
import com.raellacerda.developer.cotapass.trips.NightSkySheet
import com.raellacerda.developer.cotapass.trips.TripNotice

@Composable
internal fun CustomsGuideScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    var linkError by remember { mutableStateOf(false) }
    NightSkySheet("Guia Alfandegário", "Fechar", onBack) {
        Text("Fontes revisadas em ${CustomsGuide.reviewedOn}", style = MaterialTheme.typography.bodySmall)
        if (linkError) TripNotice("Não foi possível abrir o link.", isError = true)
        CustomsGuide.sections.forEach { section ->
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(section.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                    Text(section.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
