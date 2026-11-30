package com.raellacerda.developer.cotapass.receipts

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.domain.ReceiptCurrency
import com.cotapass.feature.receipts.ui.ReceiptScannerEffect
import com.cotapass.feature.receipts.ui.ReceiptScannerEvent
import com.cotapass.feature.receipts.ui.ReceiptScannerState
import com.cotapass.feature.receipts.ui.ReceiptScannerViewModel
import com.cotapass.feature.receipts.ui.ScannerPhase
import com.raellacerda.developer.cotapass.trips.PickTripDate
import com.raellacerda.developer.cotapass.trips.TripNotice
import com.raellacerda.developer.cotapass.trips.formatTripDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private data class PhotoImport(val uri: Uri, val captureName: String? = null)

@Composable
internal fun ReceiptScannerScreen(model: ReceiptScannerViewModel, onClose: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    val context = LocalContext.current
    val resolver = context.contentResolver
    var photoImport by remember { mutableStateOf<PhotoImport?>(null) }
    var pendingCapture by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraError by rememberSaveable { mutableStateOf<String?>(null) }
    var dateOpen by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            cameraError = null
            photoImport = PhotoImport(uri)
        }
    }
    val camera = rememberLauncherForActivityResult(CaptureReceiptPhoto()) { success ->
        val name = pendingCapture
        pendingCapture = null
        if (name != null) {
            if (success) {
                val file = context.cacheDir.resolve("receipt-camera").resolve(name)
                photoImport = PhotoImport(context.receiptCaptureUri(file), name)
            } else {
                context.removeReceiptCapture(name)
            }
        }
    }
    val canPick = !state.isBusy && photoImport == null && pendingCapture == null
    val preview by produceState<Bitmap?>(null, model, state.photoRevision) {
        val bytes = model.photoBytes()
        value = bytes?.let { withContext(Dispatchers.Default) { decodeReceiptPreview(it) } }
    }

    BackHandler(enabled = state.phase == ScannerPhase.SAVING) {}
    LaunchedEffect(model) {
        model.effects.collect {
            when (it) {
                is ReceiptScannerEffect.Saved -> close()
            }
        }
    }
    LaunchedEffect(photoImport) {
        val selected = photoImport ?: return@LaunchedEffect
        val bytes = try {
            withContext(Dispatchers.IO) { resolver.readReceiptImage(selected.uri) }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        } finally {
            selected.captureName?.let { name ->
                withContext(NonCancellable + Dispatchers.IO) { context.removeReceiptCapture(name) }
            }
        }
        model.onEvent(bytes?.let { ReceiptScannerEvent.PhotoSelected(it) } ?: ReceiptScannerEvent.ImportFailed)
        photoImport = null
    }

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TextButton(onClick = onClose, enabled = state.phase != ScannerPhase.SAVING) { Text("Voltar à viagem") }
            Text("Adicionar nota", style = MaterialTheme.typography.headlineLarge)

            OutlinedButton(
                onClick = { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                enabled = canPick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.photoRevision == 0) "Selecionar foto" else "Trocar foto")
            }
            OutlinedButton(
                onClick = {
                    cameraError = null
                    try {
                        val capture = context.newReceiptCapture()
                        pendingCapture = capture.name
                        camera.launch(context.receiptCaptureUri(capture))
                    } catch (failure: Exception) {
                        pendingCapture?.let { context.removeReceiptCapture(it) }
                        pendingCapture = null
                        cameraError = when (failure) {
                            is ActivityNotFoundException -> "Nenhum app de câmera disponível. Selecione uma foto."
                            is SecurityException -> "Não foi possível acessar a câmera. Selecione uma foto."
                            else -> "Não foi possível iniciar a captura. Tente novamente ou selecione uma foto."
                        }
                    }
                },
                enabled = canPick,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Tirar foto") }
            cameraError?.let { TripNotice(it, isError = true) }
            preview?.let { photo ->
                Image(
                    bitmap = photo.asImageBitmap(),
                    contentDescription = "Foto selecionada do comprovante",
                    modifier = Modifier.fillMaxWidth().heightIn(max = 160.dp),
                )
            }

            when {
                photoImport != null -> CircularProgressIndicator()
                state.phase == ScannerPhase.READING -> {
                    CircularProgressIndicator()
                    Text("Lendo texto do recibo…")
                    TextButton(onClick = { model.onEvent(ReceiptScannerEvent.CancelReading) }) { Text("Cancelar leitura") }
                }
                state.canReview -> {
                    Text("Confira os dados do recibo antes de salvar.")
                    ReceiptFields(state, model::onEvent, onDate = { dateOpen = true })
                }
            }
            state.error?.let { TripNotice(it, isError = true) }
            if (state.canReview) {
                Button(
                    onClick = { model.onEvent(ReceiptScannerEvent.Save) },
                    enabled = canPick,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (state.isBusy) "Salvando…" else "Salvar nota") }
            }
        }
    }
    if (dateOpen) {
        PickTripDate(
            initialDay = state.purchaseDay,
            onDismiss = { dateOpen = false },
            onChoose = { day ->
                model.onEvent(ReceiptScannerEvent.DateChanged(day))
                dateOpen = false
            },
        )
    }
}

@Composable
private fun ReceiptFields(state: ReceiptScannerState, onEvent: (ReceiptScannerEvent) -> Unit, onDate: () -> Unit) {
    val enabled = !state.isBusy
    OutlinedTextField(
        value = state.merchant,
        onValueChange = { onEvent(ReceiptScannerEvent.MerchantChanged(it)) },
        label = { Text("Estabelecimento") },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        enabled = enabled,
    )
    Text("Moeda da compra")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReceiptCurrency.entries.forEach { currency ->
            FilterChip(
                selected = state.currency == currency,
                onClick = { onEvent(ReceiptScannerEvent.CurrencyChanged(currency)) },
                label = { Text(currency.code) },
                enabled = enabled,
            )
        }
    }
    ReceiptAmountField("Valor original", state.originalAmount, enabled) {
        onEvent(ReceiptScannerEvent.AmountChanged(it))
    }
    if (state.currency != ReceiptCurrency.USD) {
        ReceiptAmountField("Equivalente em USD", state.usdAmount, enabled) {
            onEvent(ReceiptScannerEvent.UsdAmountChanged(it))
        }
    }
    Text("Classificação")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ReceiptClassification.entries.forEach { classification ->
            FilterChip(
                selected = state.classification == classification,
                onClick = { onEvent(ReceiptScannerEvent.ClassificationChanged(classification)) },
                label = { Text(classification.label) },
                enabled = enabled,
            )
        }
    }
    OutlinedButton(onClick = onDate, enabled = enabled) {
        Text("Data da compra · ${formatTripDate(state.purchaseDay)}")
    }
}

@Composable
private fun ReceiptAmountField(label: String, value: String, enabled: Boolean, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        enabled = enabled,
    )
}
