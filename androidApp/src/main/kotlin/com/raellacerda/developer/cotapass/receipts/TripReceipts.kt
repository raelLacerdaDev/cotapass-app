package com.raellacerda.developer.cotapass.receipts

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.receipts.ui.QuotaSummary
import com.cotapass.feature.receipts.ui.ReceiptFilterMode
import com.cotapass.feature.receipts.ui.TripReceiptsState
import com.cotapass.feature.receipts.ui.TripReceiptsViewModel
import com.raellacerda.developer.cotapass.trips.TripNotice
import com.raellacerda.developer.cotapass.trips.formatTripDate
import com.raellacerda.developer.cotapass.trips.tripCardColor
import com.raellacerda.developer.cotapass.trips.tripCardInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun TripReceipts(model: TripReceiptsViewModel, modifier: Modifier = Modifier, onAdd: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var opening by rememberSaveable { mutableStateOf<String?>(null) }
    var newFilter by rememberSaveable { mutableStateOf(false) }
    val receiptToDelete = state.receipts.firstOrNull { it.id == deleting }

    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.quota?.let { quota -> item { QuotaCard(quota) } }
        state.quotaError?.let { error -> item { TripNotice(error, isError = true) } }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Notas da viagem", style = MaterialTheme.typography.titleLarge)
                Button(onClick = onAdd, modifier = Modifier.fillMaxWidth()) { Text("Adicionar nota") }
                state.deleteError?.let { TripNotice(it, isError = true) }
                when {
                    state.isLoading -> CircularProgressIndicator()
                    state.loadError != null -> {
                        TripNotice(requireNotNull(state.loadError), isError = true)
                        TextButton(onClick = model::retry) { Text("Tentar novamente") }
                    }
                    else -> {
                        ReceiptFilters(state, model) { newFilter = true }
                        when {
                            state.receipts.isEmpty() -> Text("Nenhuma nota cadastrada.")
                            state.visibleReceipts.isEmpty() -> Text("Nenhuma nota corresponde aos filtros.")
                        }
                    }
                }
            }
        }
        items(state.visibleReceipts, key = { it.id }) { receipt ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = tripCardColor(),
                contentColor = tripCardInk,
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(receipt.merchant, style = MaterialTheme.typography.titleMedium)
                    Text("${receipt.amountLabel} · ${formatTripDate(receipt.purchaseDay)}")
                    Text(receipt.classificationLabel)
                    FlowRow {
                        if (receipt.hasPhoto) {
                            TextButton(onClick = { opening = receipt.id }) { Text("Ver foto", color = tripCardInk) }
                        }
                        TextButton(onClick = { deleting = receipt.id }, enabled = state.deletingId == null) {
                            Text("Excluir nota", color = tripCardInk)
                        }
                    }
                }
            }
        }
    }

    if (newFilter) {
        NewReceiptFilterDialog(onClose = { newFilter = false }) { id ->
            model.selectCustom(id)
            newFilter = false
        }
    }
    if (receiptToDelete != null) {
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Excluir nota?") },
            text = { Text("A nota de ${receiptToDelete.merchant} e sua foto serão removidas.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    model.delete(receiptToDelete.id)
                }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
    opening?.let { id -> StoredReceiptPhoto(model, id) { opening = null } }
}

@Composable
private fun QuotaCard(summary: QuotaSummary) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = tripCardColor(),
        contentColor = tripCardInk,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Resumo da cota", style = MaterialTheme.typography.titleLarge)
            LinearProgressIndicator(progress = { summary.progress.toFloat() }, modifier = Modifier.fillMaxWidth())
            summary.amounts.forEach { amount ->
                val values = listOfNotNull(amount.usd, amount.converted).joinToString(" · ")
                Text("${amount.label}  ${values}", style = MaterialTheme.typography.bodyMedium)
            }
            summary.exchangeNote?.let { note ->
                val date = summary.referenceDay?.let { " · ${formatTripDate(it)}" }.orEmpty()
                Text(note + date, style = MaterialTheme.typography.bodySmall)
            }
            Text("Estimativa para bagagem acompanhada, com base na classificação informada.",
                style = MaterialTheme.typography.bodySmall)
            summary.alert?.let { TripNotice(it, isError = true) }
        }
    }
}

@Composable
private fun ReceiptFilters(state: TripReceiptsState, model: TripReceiptsViewModel, onNewFilter: () -> Unit) {
    OutlinedTextField(
        value = state.query,
        onValueChange = model::search,
        label = { Text("Buscar notas") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    if (state.query.isNotEmpty()) {
        TextButton(onClick = { model.search("") }) { Text("Limpar busca") }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReceiptFilterMode.entries.forEach { mode ->
            FilterChip(
                selected = state.activeFilterId == null && state.filterMode == mode,
                onClick = { model.selectMode(mode) },
                label = { Text(mode.label) },
            )
        }
        state.savedFilters.forEach { filter ->
            FilterChip(
                selected = state.activeFilterId == filter.id,
                onClick = { model.selectCustom(filter.id) },
                label = { Text(filter.name) },
            )
        }
    }
    FlowRow {
        TextButton(onClick = onNewFilter) { Text("Novo filtro personalizado") }
        state.activeFilter?.let { filter ->
            TextButton(onClick = { model.deleteFilter(filter.id) }) { Text("Remover filtro") }
        }
    }
    state.filterError?.let { TripNotice(it, isError = true) }
}

private data class PhotoPreview(val loading: Boolean = true, val bitmap: Bitmap? = null)

@Composable
private fun StoredReceiptPhoto(model: TripReceiptsViewModel, id: String, onClose: () -> Unit) {
    val preview by produceState(PhotoPreview(), model, id) {
        val bytes = model.loadPhoto(id)
        val bitmap = bytes?.let { withContext(Dispatchers.Default) { decodeReceiptPreview(it) } }
        value = PhotoPreview(false, bitmap)
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Foto do comprovante") },
        text = {
            val bitmap = preview.bitmap
            when {
                preview.loading -> CircularProgressIndicator()
                bitmap == null -> Text("Foto indisponível.")
                else -> Image(
                    bitmap.asImageBitmap(),
                    contentDescription = "Foto do comprovante salvo",
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Fechar") } },
    )
}
