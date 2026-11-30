package com.raellacerda.developer.cotapass.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.settings.domain.AppTheme
import com.cotapass.feature.settings.domain.DefaultEntryMode
import com.cotapass.feature.settings.ui.SettingsViewModel
import com.raellacerda.developer.cotapass.trips.TripNotice
import com.raellacerda.developer.cotapass.trips.formatTripDate

@Composable
internal fun SettingsScreen(model: SettingsViewModel, onBack: () -> Unit, onExchange: () -> Unit, onGuide: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val preferences = state.preferences

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TextButton(onClick = onBack) { Text("Minhas Viagens") }
            Text("Ajustes", style = MaterialTheme.typography.headlineLarge)
            OutlinedButton(onClick = onGuide, modifier = Modifier.fillMaxWidth()) { Text("Guia Alfandegário") }
            state.writeError?.let { TripNotice(it, isError = true) }
            when {
                state.isLoading -> CircularProgressIndicator()
                state.loadError != null -> {
                    TripNotice(requireNotNull(state.loadError), isError = true)
                    TextButton(onClick = model::retry) { Text("Tentar novamente") }
                }
                else -> {
                    Text("Tema", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppTheme.entries.forEach { theme ->
                            FilterChip(
                                selected = preferences.theme == theme,
                                onClick = { model.setTheme(theme) },
                                label = { Text(theme.label) },
                                enabled = !state.isUpdating,
                            )
                        }
                    }

                    Text("Modalidade padrão de Nova Viagem", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DefaultEntryMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.defaultEntryMode == mode,
                                onClick = { model.setDefaultEntryMode(mode) },
                                label = { Text(mode.label) },
                                enabled = !state.isUpdating,
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Alerta aos 80% da cota", modifier = Modifier.weight(1f))
                        Switch(
                            checked = preferences.quotaAlertEnabled,
                            onCheckedChange = model::setQuotaAlertEnabled,
                            enabled = !state.isUpdating,
                            modifier = Modifier.semantics { contentDescription = "Alerta aos 80% da cota" },
                        )
                    }

                    OutlinedButton(onClick = onExchange, modifier = Modifier.fillMaxWidth()) {
                        Text("Moeda e PTAX")
                    }
                    Text("Moeda de exibição · ${preferences.displayCurrency.code}")
                    val quote = preferences.manualPtax
                    if (quote == null) {
                        Text("Cotação manual ainda não cadastrada.")
                    } else {
                        Text("US$ 1 = R$ ${quote.rateText} · Manual · ${formatTripDate(quote.referenceEpochDay)}")
                    }
                }
            }
        }
    }
}
