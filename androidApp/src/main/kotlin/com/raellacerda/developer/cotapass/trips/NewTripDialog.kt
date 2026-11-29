package com.raellacerda.developer.cotapass.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.trips.ui.NewTripEffect
import com.cotapass.feature.trips.ui.NewTripEvent
import com.cotapass.feature.trips.ui.NewTripViewModel
import com.cotapass.feature.trips.ui.TripCurrency
import com.cotapass.feature.trips.ui.TripEntryMode

private enum class DateField { START, END }

@Composable
internal fun NewTripDialog(model: NewTripViewModel, onCancel: () -> Unit, onSaved: (String) -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    var dateField by rememberSaveable { mutableStateOf<DateField?>(null) }
    val notifySaved by rememberUpdatedState(onSaved)
    LaunchedEffect(model) {
        model.effects.collect { effect ->
            when (effect) {
                is NewTripEffect.Saved -> notifySaved(effect.tripId)
            }
        }
    }

    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("Nova viagem", style = MaterialTheme.typography.headlineMedium)
            OutlinedTextField(
                value = state.title,
                onValueChange = { model.onEvent(NewTripEvent.TitleChanged(it)) },
                label = { Text("Título") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSaving,
            )
            OutlinedTextField(
                value = state.destination,
                onValueChange = { model.onEvent(NewTripEvent.DestinationChanged(it)) },
                label = { Text("Destino") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !state.isSaving,
            )
            Text("Via de entrada", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TripEntryMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.entryMode == mode,
                        onClick = { model.onEvent(NewTripEvent.EntryModeChanged(mode)) },
                        label = { Text(mode.label) },
                        enabled = !state.isSaving,
                    )
                }
            }
            Text("Moeda da viagem", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                TripCurrency.entries.forEach { currency ->
                    FilterChip(
                        selected = state.currency == currency,
                        onClick = { model.onEvent(NewTripEvent.CurrencyChanged(currency)) },
                        label = { Text(currency.code) },
                        enabled = !state.isSaving,
                    )
                }
            }
            OutlinedButton(
                onClick = { dateField = DateField.START },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val date = state.startsOnEpochDay?.let(::formatTripDate)
                Text(if (date == null) "Selecionar início" else "Início · $date")
            }
            OutlinedButton(
                onClick = { dateField = DateField.END },
                enabled = !state.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                val date = state.endsOnEpochDay?.let(::formatTripDate)
                Text(if (date == null) "Selecionar fim (opcional)" else "Fim · $date")
            }
            if (state.endsOnEpochDay != null) {
                TextButton(
                    onClick = { model.onEvent(NewTripEvent.EndDateChanged(null)) },
                    enabled = !state.isSaving,
                ) { Text("Remover data final") }
            }
            state.error?.let { TripNotice(it, isError = true) }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onCancel, enabled = !state.isSaving) { Text("Cancelar") }
                Button(
                    onClick = { model.onEvent(NewTripEvent.Save) },
                    enabled = !state.isSaving,
                ) { Text(if (state.isSaving) "Salvando…" else "Salvar viagem") }
            }
        }
    }

    dateField?.let { field ->
        val initialDay = when (field) {
            DateField.START -> state.startsOnEpochDay
            DateField.END -> state.endsOnEpochDay ?: state.startsOnEpochDay
        }
        PickTripDate(
            initialDay = initialDay,
            onDismiss = { dateField = null },
            onChoose = { day ->
                model.onEvent(
                    when (field) {
                        DateField.START -> NewTripEvent.StartDateChanged(day)
                        DateField.END -> NewTripEvent.EndDateChanged(day)
                    },
                )
                dateField = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickTripDate(initialDay: Long?, onDismiss: () -> Unit, onChoose: (Long) -> Unit) {
    val picker = rememberDatePickerState(initialSelectedDateMillis = initialDay?.times(MILLIS_PER_DAY))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { picker.selectedDateMillis?.let { onChoose(it / MILLIS_PER_DAY) } },
                enabled = picker.selectedDateMillis != null,
            ) { Text("Confirmar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    ) {
        DatePicker(state = picker)
    }
}
