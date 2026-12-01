package com.raellacerda.developer.cotapass.trips

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.trips.ui.NewTripEffect
import com.cotapass.feature.trips.ui.NewTripEvent
import com.cotapass.feature.trips.ui.NewTripViewModel
import com.cotapass.feature.trips.ui.TripCurrency
import com.cotapass.feature.trips.ui.TripEntryMode
import java.util.Locale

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

    NightSkySheet("Nova viagem", "Cancelar", onCancel, state.isSaving) {
        SheetField("Título", state.title, "Ex.: Férias em família", !state.isSaving) {
            model.onEvent(NewTripEvent.TitleChanged(it))
        }
        SheetField("Destino", state.destination, "Ex.: Miami, EUA", !state.isSaving) {
            model.onEvent(NewTripEvent.DestinationChanged(it))
        }
        SheetDate(state.startsOnEpochDay?.let { "Início · ${formatTripDate(it)}" } ?: "Selecionar início",
            !state.isSaving) { dateField = DateField.START }
        SheetDate(state.endsOnEpochDay?.let { "Fim · ${formatTripDate(it)}" } ?: "Selecionar fim (opcional)",
            !state.isSaving) { dateField = DateField.END }
        if (state.endsOnEpochDay != null) {
            TextButton(
                onClick = { model.onEvent(NewTripEvent.EndDateChanged(null)) },
                enabled = !state.isSaving,
            ) { Text("Remover data final") }
        }
        SheetChoices("Via de entrada", TripEntryMode.entries, state.entryMode, !state.isSaving, { it.label }) {
            model.onEvent(NewTripEvent.EntryModeChanged(it))
        }
        SheetChoices("Moeda da viagem", TripCurrency.entries, state.currency, !state.isSaving, { it.code }) {
            model.onEvent(NewTripEvent.CurrencyChanged(it))
        }
        state.error?.let { message ->
            val request = remember { BringIntoViewRequester() }
            Box(Modifier.bringIntoViewRequester(request)) { TripNotice(message, isError = true) }
            LaunchedEffect(message) { request.bringIntoView() }
        }

        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = { model.onEvent(NewTripEvent.Save) },
            enabled = !state.isSaving,
        ) { Text(if (state.isSaving) "Salvando…" else "Salvar viagem") }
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
    val context = LocalContext.current
    val current = LocalConfiguration.current
    val localized = remember(current, context) {
        context.createConfigurationContext(Configuration(current).apply {
            setLocale(Locale.forLanguageTag("pt-BR"))
        })
    }
    CompositionLocalProvider(
        LocalConfiguration provides localized.resources.configuration,
    ) {
        val picker = rememberDatePickerState(initialSelectedDateMillis = initialDay?.times(MILLIS_PER_DAY))
        val colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surface)
        DatePickerDialog(
            colors = colors,
            onDismissRequest = onDismiss,
            confirmButton = {
                TextButton(
                    onClick = { picker.selectedDateMillis?.let { onChoose(it / MILLIS_PER_DAY) } },
                    enabled = picker.selectedDateMillis != null,
                ) { Text("Confirmar") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
        ) {
            // The dialog owns a separate composition for its localized Material labels.
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides localized.resources.configuration,
                LocalResources provides localized.resources,
            ) {
                DatePicker(state = picker, colors = colors)
            }
        }
    }
}
