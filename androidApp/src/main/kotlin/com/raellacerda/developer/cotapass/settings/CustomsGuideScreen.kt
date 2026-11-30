package com.raellacerda.developer.cotapass.settings

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler
import com.cotapass.feature.settings.ui.CustomsGuide
import com.raellacerda.developer.cotapass.trips.NightSkyPanel
import com.raellacerda.developer.cotapass.trips.NightSkySheet
import com.raellacerda.developer.cotapass.trips.TripNotice

@Composable
internal fun CustomsGuideScreen(onBack: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    var linkError by remember { mutableStateOf(false) }
    NightSkySheet("Guia Alfandegário", "Fechar", onBack) {
        Text("Fontes revisadas em ${CustomsGuide.reviewedOn}")
        if (linkError) TripNotice("Não foi possível abrir o link.", isError = true)
        CustomsGuide.sections.forEach { section ->
            NightSkyPanel(section.title) {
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
