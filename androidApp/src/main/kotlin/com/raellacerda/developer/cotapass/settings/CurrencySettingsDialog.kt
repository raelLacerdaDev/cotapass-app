package com.raellacerda.developer.cotapass.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.settings.domain.DisplayCurrency
import com.cotapass.feature.settings.ui.CurrencySettingsEffect
import com.cotapass.feature.settings.ui.CurrencySettingsEvent
import com.cotapass.feature.settings.ui.CurrencySettingsViewModel
import com.raellacerda.developer.cotapass.trips.NightSkySheet
import com.raellacerda.developer.cotapass.trips.PickTripDate
import com.raellacerda.developer.cotapass.trips.TripNotice
import com.raellacerda.developer.cotapass.trips.formatTripDate
import com.raellacerda.developer.cotapass.trips.todayEpochDay

@Composable
internal fun CurrencySettingsDialog(model: CurrencySettingsViewModel, onClose: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val close by rememberUpdatedState(onClose)

    LaunchedEffect(model) {
        model.effects.collect {
            when (it) {
                CurrencySettingsEffect.Saved -> close()
            }
        }
    }

    NightSkySheet("Moeda e PTAX", "Cancelar", onClose, state.isSaving) {
        when {
            state.isLoading -> CircularProgressIndicator()
            state.loadError != null -> {
                TripNotice(requireNotNull(state.loadError), isError = true)
                TextButton(onClick = { model.onEvent(CurrencySettingsEvent.Retry) }) { Text("Tentar novamente") }
            }
            else -> {
                Text("Moeda de exibição", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DisplayCurrency.entries.forEach { currency ->
                        FilterChip(
                            selected = state.currency == currency,
                            onClick = { model.onEvent(CurrencySettingsEvent.CurrencyChanged(currency)) },
                            label = { Text(currency.code) },
                            enabled = !state.isSaving,
                        )
                    }
                }
                Text("Cotação manual · reais por US$ 1")
                Text("A PTAX oficial tem prioridade quando disponível.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = state.rateInput,
                    onValueChange = { model.onEvent(CurrencySettingsEvent.RateChanged(it)) },
                    label = { Text("Cotação (R$)") },
                    placeholder = { Text("Exemplo: 5,65") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = !state.isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(
                    onClick = { pickingDate = true },
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(state.referenceEpochDay?.let(::formatTripDate) ?: "Selecionar data de referência")
                }
                if (state.rateInput.isNotEmpty() || state.referenceEpochDay != null) {
                    TextButton(
                        onClick = { model.onEvent(CurrencySettingsEvent.ClearQuote) },
                        enabled = !state.isSaving,
                    ) { Text("Remover cotação") }
                }

                OutlinedTextField(
                    value = state.eurRateInput,
                    onValueChange = { model.onEvent(CurrencySettingsEvent.EurRateChanged(it)) },
                    label = { Text("Taxa manual (€ por US$ 1)") },
                    supportingText = { Text("Opcional. Usada na exibição em EUR.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = !state.isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                state.error?.let { TripNotice(it, isError = true) }
            }
        }
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = { model.onEvent(CurrencySettingsEvent.Save(todayEpochDay())) },
            enabled = !state.isSaving && !state.isLoading && state.loadError == null,
        ) { Text(if (state.isSaving) "Salvando…" else "Salvar ajustes") }
    }

    if (pickingDate) {
        PickTripDate(
            initialDay = state.referenceEpochDay ?: todayEpochDay(),
            onDismiss = { pickingDate = false },
            onChoose = { day ->
                model.onEvent(CurrencySettingsEvent.DateChanged(day))
                pickingDate = false
            },
        )
    }
}
