package com.raellacerda.developer.cotapass.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cotapass.feature.receipts.ui.ReceiptViewModels
import com.cotapass.feature.trips.ui.TripEntryMode
import com.cotapass.feature.trips.ui.TripListItem
import com.cotapass.feature.trips.ui.TripsListViewModel
import com.raellacerda.developer.cotapass.receipts.TripReceipts
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal const val MILLIS_PER_DAY = 86_400_000L

internal fun todayEpochDay(): Long {
    val now = System.currentTimeMillis()
    return Math.floorDiv(now + TimeZone.getDefault().getOffset(now), MILLIS_PER_DAY)
}

internal fun formatTripDate(day: Long): String {
    val formatter = DateFormat.getDateInstance(DateFormat.MEDIUM, Locale.forLanguageTag("pt-BR"))
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date(day * MILLIS_PER_DAY))
}

@Composable
internal fun TripsScreen(
    model: TripsListViewModel,
    onCreate: () -> Unit,
    onSettings: () -> Unit,
    canCreate: Boolean,
    onSelect: (String) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingDelete = state.trips.firstOrNull { it.id == pendingDeleteId }

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Minhas Viagens", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onSettings) { Text("Ajustes") }
            }
            Button(onClick = onCreate, enabled = canCreate, modifier = Modifier.fillMaxWidth()) {
                Text("Nova viagem")
            }
            OutlinedTextField(
                value = state.query,
                onValueChange = model::search,
                label = { Text("Buscar por título ou destino") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            state.deleteError?.let { TripNotice(it, isError = true) }
            when {
                state.isLoading -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.loadError != null -> {
                    TripNotice(requireNotNull(state.loadError), isError = true)
                    TextButton(onClick = model::retry) { Text("Tentar novamente") }
                }
                state.trips.isEmpty() -> TripNotice("Nenhuma viagem cadastrada.")
                state.visibleTrips.isEmpty() -> {
                    Text("Nenhuma viagem encontrada.")
                    TextButton(onClick = { model.search("") }) { Text("Limpar busca") }
                }
                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(state.visibleTrips, key = { it.id }) { trip ->
                        TripCard(
                            trip = trip,
                            onSelect = { onSelect(trip.id) },
                            onDelete = { pendingDeleteId = trip.id },
                            canDelete = state.deletingId == null,
                        )
                    }
                }
            }
        }
    }

    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text("Excluir viagem?") },
            text = { Text("A viagem ${pendingDelete.title} e os recibos vinculados serão excluídos.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDeleteId = null
                    model.delete(pendingDelete.id)
                }) { Text("Excluir", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { pendingDeleteId = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun TripCard(trip: TripListItem, onSelect: () -> Unit, onDelete: () -> Unit, canDelete: Boolean) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = tripCardColor(),
        contentColor = tripCardInk,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            TripDetails(trip)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onSelect) { Text("Abrir viagem", color = tripCardInk) }
                TextButton(onClick = onDelete, enabled = canDelete) { Text("Excluir viagem", color = if (canDelete) tripCardInk else tripCardInk.copy(alpha = 0.45f)) }
            }
        }
    }
}

@Composable
private fun TripDetails(trip: TripListItem) {
    val period = remember(trip.startsOnEpochDay, trip.endsOnEpochDay) {
        val start = formatTripDate(trip.startsOnEpochDay)
        trip.endsOnEpochDay?.let { "$start – ${formatTripDate(it)}" } ?: start
    }
    Text(trip.title, style = MaterialTheme.typography.titleLarge)
    Text(trip.destination, style = MaterialTheme.typography.bodyMedium)
    Text(period, style = MaterialTheme.typography.bodyMedium)
    Text("${trip.entryMode.label}  ·  ${trip.currencyCode}", style = MaterialTheme.typography.labelLarge)
}

@Composable
internal fun SelectedTripScreen(
    id: String,
    model: TripsListViewModel,
    onBack: () -> Unit,
    onAddReceipt: (String) -> Unit,
    onOpenReceipt: (String, TripEntryMode) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    val trip = state.trips.firstOrNull { it.id == id }
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TextButton(onClick = onBack) { Text("Minhas Viagens") }
            Text("Minha viagem", style = MaterialTheme.typography.headlineMedium)
            when {
                state.isLoading -> CircularProgressIndicator()
                state.loadError != null -> {
                    TripNotice(requireNotNull(state.loadError), isError = true)
                    TextButton(onClick = model::retry) { Text("Tentar novamente") }
                }
                trip == null -> TripNotice("Viagem indisponível.")
                else -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = tripCardColor(),
                        contentColor = tripCardInk,
                    ) {
                        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TripDetails(trip)
                        }
                    }
                    val receipts = viewModel { ReceiptViewModels.list(id, trip.entryMode) }
                    TripReceipts(
                        trip, receipts, Modifier.weight(1f),
                        onOpenReceipt = { onOpenReceipt(it, trip.entryMode) },
                        onAdd = { onAddReceipt(trip.currencyCode) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun TripNotice(message: String, isError: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val announcement = if (isError) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isError) colors.errorContainer else colors.surfaceVariant,
        contentColor = if (isError) colors.onErrorContainer else colors.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth().then(announcement),
    ) {
        Text(message, modifier = Modifier.padding(14.dp), style = MaterialTheme.typography.bodyMedium)
    }
}
