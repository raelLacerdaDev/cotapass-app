package com.raellacerda.developer.cotapass.receipts

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.ui.ReceiptDetailEffect
import com.cotapass.feature.receipts.ui.ReceiptDetailEvent
import com.cotapass.feature.receipts.ui.ReceiptDetailViewModel
import com.raellacerda.developer.cotapass.trips.TripNotice
import com.raellacerda.developer.cotapass.trips.formatTripDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ReceiptDetailScreen(model: ReceiptDetailViewModel, onClose: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    BackHandler(enabled = state.isWorking) {}
    LaunchedEffect(model) {
        model.effects.collect { effect ->
            when (effect) {
                ReceiptDetailEffect.Deleted -> onClose()
            }
        }
    }

    Surface {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TextButton(onClick = onClose, enabled = !state.isWorking) { Text("Minha viagem") }
            Text("Detalhes da nota", style = MaterialTheme.typography.headlineMedium)
            val receipt = state.receipt
            val loadError = state.loadError
            when {
                state.isLoading -> CircularProgressIndicator()
                loadError != null -> {
                    TripNotice(loadError, isError = true)
                    TextButton(onClick = { model.onEvent(ReceiptDetailEvent.Retry) }) { Text("Tentar novamente") }
                }
                receipt == null -> TripNotice("Nota indisponível.")
                else -> {
                    Text(receipt.merchant, style = MaterialTheme.typography.titleLarge)
                    Text("Data da compra · ${formatTripDate(receipt.purchaseDay)}")
                    Text("Valor original · ${receipt.amountLabel}")
                    Text("Equivalente registrado · ${receipt.usdLabel}")
                    if (receipt.hasPhoto) ReceiptDetailPhoto(model) else Text("Nota sem foto.")
                    Text("Classificação", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReceiptClassification.entries.forEach { classification ->
                            FilterChip(
                                selected = state.selected == classification,
                                onClick = { model.onEvent(ReceiptDetailEvent.ClassificationChanged(classification)) },
                                enabled = !state.isWorking,
                                label = { Text(classification.label) },
                            )
                        }
                    }
                    Text("Impacto na cota", style = MaterialTheme.typography.titleMedium)
                    val impact = state.impact
                    if (impact == null) {
                        TripNotice("Impacto indisponível para os valores registrados.")
                    } else {
                        Text("Usado antes · ${impact.beforeUsed}")
                        Text("Usado com a classificação selecionada · ${impact.afterUsed}")
                        Text("Imposto estimado · ${impact.beforeTax} → ${impact.afterTax}")
                    }
                    state.message?.let { TripNotice(it) }
                    state.actionError?.let { TripNotice(it, isError = true) }
                    Button(
                        onClick = { model.onEvent(ReceiptDetailEvent.Save) },
                        enabled = state.hasChanges && !state.isWorking,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Salvar classificação") }
                    TextButton(
                        onClick = { model.onEvent(ReceiptDetailEvent.RequestDelete) },
                        enabled = !state.isWorking,
                    ) { Text("Excluir nota") }
                }
            }
        }
    }

    if (state.confirmDelete) {
        AlertDialog(
            onDismissRequest = { model.onEvent(ReceiptDetailEvent.CancelDelete) },
            title = { Text("Excluir nota?") },
            text = { Text("A nota e sua foto serão removidas da viagem.") },
            confirmButton = { TextButton(onClick = { model.onEvent(ReceiptDetailEvent.ConfirmDelete) }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { model.onEvent(ReceiptDetailEvent.CancelDelete) }) { Text("Cancelar") } },
        )
    }
}

private data class DetailPhoto(val loading: Boolean = true, val image: Bitmap? = null)

@Composable
private fun ReceiptDetailPhoto(model: ReceiptDetailViewModel) {
    val photo by produceState(DetailPhoto(), model) {
        val bytes = model.loadPhoto()
        value = DetailPhoto(false, bytes?.let { withContext(Dispatchers.Default) { decodeReceiptPreview(it) } })
    }
    val image = photo.image
    when {
        photo.loading -> CircularProgressIndicator()
        image == null -> Text("Foto indisponível.")
        else -> Image(
            image.asImageBitmap(), contentDescription = "Foto do comprovante salvo",
            modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
        )
    }
}
