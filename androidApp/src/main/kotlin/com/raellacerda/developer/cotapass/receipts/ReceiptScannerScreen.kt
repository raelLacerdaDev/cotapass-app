package com.raellacerda.developer.cotapass.receipts

import android.content.ActivityNotFoundException
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.domain.ReceiptCurrency
import com.cotapass.feature.receipts.ui.ReceiptScannerEffect
import com.cotapass.feature.receipts.ui.ReceiptScannerEvent
import com.cotapass.feature.receipts.ui.ReceiptScannerState
import com.cotapass.feature.receipts.ui.ReceiptScannerViewModel
import com.cotapass.feature.receipts.ui.ScannerPhase
import com.raellacerda.developer.cotapass.R
import com.raellacerda.developer.cotapass.trips.PickTripDate
import com.raellacerda.developer.cotapass.trips.TripNotice
import com.raellacerda.developer.cotapass.trips.formatTripDate
import com.raellacerda.developer.cotapass.trips.nightSkyContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

private data class PhotoImport(val uri: Uri, val captureName: String? = null)

@Composable
internal fun ReceiptScannerScreen(model: ReceiptScannerViewModel, destination: String?, currency: String, onClose: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    val context = LocalContext.current
    val resolver = context.contentResolver
    var photoImport by remember { mutableStateOf<PhotoImport?>(null) }
    var pendingCapture by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraError by rememberSaveable { mutableStateOf<String?>(null) }
    var needsPhoto by rememberSaveable { mutableStateOf(false) }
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

    val capturePhoto = {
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
    }

    val colors = MaterialTheme.colorScheme
    Surface(color = colors.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().nightSkyContent().padding(bottom = 4.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = onClose, enabled = state.phase != ScannerPhase.SAVING, modifier = Modifier.size(42.dp)) {
                        Icon(painterResource(R.drawable.ui_back), contentDescription = "Voltar à viagem")
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Adicionar Nota", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 23.sp))
                        destination?.let {
                            Text("Destino ativo: $it • $currency", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
                if (state.photoRevision == 0) {
                    val shape = RoundedCornerShape(20.dp)
                    val border = colors.primary.copy(alpha = 0.30f)
                    Column(
                        Modifier.fillMaxWidth().clip(shape).background(colors.surfaceVariant)
                            .drawBehind {
                                drawRoundRect(border, cornerRadius = CornerRadius(20.dp.toPx()),
                                    style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 2.dp.toPx()))))
                            }.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Column(Modifier.fillMaxWidth().clickable(
                            enabled = canPick, role = Role.Button, onClickLabel = "Tirar foto", onClick = capturePhoto,
                        ).padding(vertical = 3.dp), horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(colors.primary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.ui_camera), null, Modifier.size(16.dp), tint = colors.primary)
                            }
                            Text("Toque para fotografar o cupom ou carregar imagem",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, lineHeight = 15.sp), textAlign = TextAlign.Center,
                                modifier = Modifier.widthIn(max = 220.dp))
                            Text("Leitura automática do recibo", color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, lineHeight = 13.sp))
                        }
                        Box(
                            Modifier.heightIn(min = 48.dp).clickable(enabled = canPick, role = Role.Button) {
                                launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }, contentAlignment = Alignment.Center,
                        ) {
                            Row(Modifier.clip(CircleShape).background(colors.background)
                                .border(1.dp, colors.primary.copy(alpha = 0.24f), CircleShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(R.drawable.ui_upload), null, Modifier.size(13.dp), tint = colors.primary)
                                Text("Carregar foto do dispositivo", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                            }
                        }
                    }
                } else {
                    Box(Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF0F131A))) {
                        preview?.let {
                            Image(it.asImageBitmap(), "Foto selecionada do comprovante",
                                Modifier.matchParentSize(), contentScale = ContentScale.Crop, alpha = 0.65f)
                        }
                        ScannerFrame(Modifier.matchParentSize().padding(10.dp), reading = state.phase == ScannerPhase.READING)
                        Text(if (state.phase == ScannerPhase.READING) "Lendo texto do recibo…" else "Revise os dados do recibo",
                            Modifier.padding(10.dp).clip(CircleShape).background(Color(0xFF8AB8F0)).padding(horizontal = 9.dp, vertical = 5.dp),
                            color = Color(0xFF0D1B2E), style = MaterialTheme.typography.labelSmall)
                    }
                    if (state.canReview) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = capturePhoto, enabled = canPick) { Text("Tirar foto") }
                        OutlinedButton(onClick = { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            enabled = canPick) { Text("Trocar foto") }
                    }
                }
                cameraError?.let { TripNotice(it, isError = true) }
                if (photoImport != null) CircularProgressIndicator()
                if (state.phase == ScannerPhase.READING) {
                    TextButton(onClick = { model.onEvent(ReceiptScannerEvent.CancelReading) }) { Text("Cancelar leitura") }
                }
                ReceiptFields(state, model::onEvent, onDate = { dateOpen = true })
                state.error?.let { TripNotice(it, isError = true) }
            }
            if (needsPhoto && state.photoRevision == 0) {
                Text("Fotografe o recibo ou escolha uma imagem antes de salvar.",
                    color = colors.error, style = MaterialTheme.typography.labelMedium)
            }
            Button(onClick = {
                if (state.canReview) model.onEvent(ReceiptScannerEvent.Save) else needsPhoto = true
            }, enabled = canPick,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Icon(painterResource(R.drawable.ui_plus), null, Modifier.size(16.dp))
                Text(if (state.phase == ScannerPhase.SAVING) "Salvando…" else "Salvar Nota na Viagem", Modifier.padding(start = 6.dp))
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
private fun ScannerFrame(modifier: Modifier, reading: Boolean) {
    val beam = if (reading) {
        rememberInfiniteTransition(label = "Leitura do recibo").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "Posição do feixe",
        )
    } else null
    Canvas(modifier) {
        val color = Color(0xFF8AB8F0)
        val inset = 5.dp.toPx()
        val length = 13.dp.toPx()
        val stroke = 2.dp.toPx()
        for (side in listOf(-1, 1)) {
            for (edge in listOf(-1, 1)) {
                val x = if (side == 1) inset else size.width - inset
                val y = if (edge == 1) inset else size.height - inset
                val corner = Offset(x, y)
                drawLine(color, corner, Offset(x + side * length, y), stroke, StrokeCap.Round)
                drawLine(color, corner, Offset(x, y + edge * length), stroke, StrokeCap.Round)
            }
        }
        beam?.let {
            val y = inset + (size.height - 2 * inset) * it.value
            drawLine(
                Brush.horizontalGradient(listOf(Color.Transparent, color, Color.Transparent)),
                Offset(0f, y), Offset(size.width, y), strokeWidth = stroke,
            )
        }
    }
}

@Composable
private fun ReceiptFields(state: ReceiptScannerState, onEvent: (ReceiptScannerEvent) -> Unit, onDate: () -> Unit) {
    val enabled = state.canReview && !state.isBusy
    val colors = MaterialTheme.colorScheme
    val label = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.4.sp)
    Surface(
        modifier = Modifier.fillMaxWidth(), color = colors.surfaceVariant,
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.onSurface.copy(alpha = 0.10f)),
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("ESTABELECIMENTO", style = label, color = colors.onSurfaceVariant)
            ReceiptInput("Estabelecimento", state.merchant, "Ex: Walgreens Pharmacy", enabled) { onEvent(ReceiptScannerEvent.MerchantChanged(it)) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("VALOR ORIGINAL (${state.currency.code})", style = label, color = colors.onSurfaceVariant)
                    ReceiptInput("Valor original", state.originalAmount, "0,00", enabled, decimal = true) { onEvent(ReceiptScannerEvent.AmountChanged(it)) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("EQUIVALENTE (USD)", style = label, color = colors.onSurfaceVariant)
                    if (state.currency == ReceiptCurrency.USD) {
                        val shape = RoundedCornerShape(12.dp)
                        Text(state.originalAmount.ifBlank { "0,00" }, Modifier.fillMaxWidth().clip(shape)
                            .background(colors.background).border(1.dp, colors.onSurface.copy(alpha = 0.10f), shape)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                            color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    } else {
                        ReceiptInput("Equivalente em USD", state.usdAmount, "0,00", enabled, decimal = true) {
                            onEvent(ReceiptScannerEvent.UsdAmountChanged(it))
                        }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = colors.onSurface.copy(alpha = 0.10f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Total Geral", color = colors.primary, style = MaterialTheme.typography.labelMedium)
                val total = if (state.currency == ReceiptCurrency.USD) state.originalAmount else state.usdAmount
                Text("US$ ${total.ifBlank { "0,00" }}", style = MaterialTheme.typography.titleLarge)
            }
        }
    }
    Text("CLASSIFICAÇÃO ALFANDEGÁRIA", style = label, color = colors.onSurfaceVariant)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ReceiptClassification.entries.forEach { classification ->
            val selected = state.classification == classification
            val taxable = classification == ReceiptClassification.QUOTA
            val shape = RoundedCornerShape(16.dp)
            val ink = if (selected && taxable) colors.error else colors.onSurfaceVariant
            Row(Modifier.fillMaxWidth().clip(shape).background(when {
                    selected && taxable -> if (com.raellacerda.developer.cotapass.trips.LocalNightSkyDark.current) Color(0xFF412B27) else Color(0xFFE9C8B9)
                    selected -> colors.primary.copy(alpha = 0.15f)
                    else -> colors.surfaceVariant
                })
                .border(1.dp, if (selected) ink.copy(alpha = 0.45f) else Color.Transparent, shape)
                .selectable(selected = selected, enabled = enabled, role = Role.RadioButton) {
                    onEvent(ReceiptScannerEvent.ClassificationChanged(classification))
                }.padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(if (taxable) "Bens para Cota / Eletrônicos" else "Uso Pessoal / Roupas / Calçados",
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, lineHeight = 15.sp), color = ink)
                    Text(if (taxable) "Consome o limite da viagem." else "Isento de imposto, não consome a cota.",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, lineHeight = 13.sp), color = ink)
                }
                Box(Modifier.size(18.dp).clip(CircleShape).border(1.dp, ink.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    if (selected) Text("✓", color = ink, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
    if (state.canReview) {
        Text("Moeda da compra", style = label)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ReceiptCurrency.entries.forEach { currency ->
                FilterChip(selected = state.currency == currency, onClick = { onEvent(ReceiptScannerEvent.CurrencyChanged(currency)) },
                    label = { Text(currency.code) }, enabled = enabled)
            }
        }
        OutlinedButton(onClick = onDate, enabled = enabled) { Text("Data da compra · ${formatTripDate(state.purchaseDay)}") }
    }
}

@Composable
private fun ReceiptInput(label: String, value: String, hint: String, enabled: Boolean, decimal: Boolean = false, onChange: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, lineHeight = 16.sp)
    val shape = RoundedCornerShape(12.dp)
    androidx.compose.foundation.text.BasicTextField(
        value = value, onValueChange = onChange, enabled = enabled, singleLine = true,
        textStyle = style.copy(color = colors.onSurface),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.primary),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text),
        decorationBox = { field ->
            Box(Modifier.fillMaxWidth().clip(shape).background(colors.background)
                .border(1.dp, colors.onSurface.copy(alpha = 0.10f), shape).padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (value.isEmpty()) Text(hint, style = style, color = colors.onSurfaceVariant)
                field()
            }
        },
    )
}
