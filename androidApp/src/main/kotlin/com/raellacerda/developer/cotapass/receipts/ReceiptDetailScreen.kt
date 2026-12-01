package com.raellacerda.developer.cotapass.receipts

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Color.Companion.White
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.ui.ReceiptDetailEffect
import com.cotapass.feature.receipts.ui.ReceiptDetailEvent
import com.cotapass.feature.receipts.ui.ReceiptDetailViewModel
import com.cotapass.feature.receipts.ui.ReceiptViewModels
import com.cotapass.feature.trips.ui.TripListItem
import com.raellacerda.developer.cotapass.R
import com.raellacerda.developer.cotapass.trips.LocalNightSkyDark
import com.raellacerda.developer.cotapass.trips.NightSkyDivider
import com.raellacerda.developer.cotapass.trips.TripNotice
import com.raellacerda.developer.cotapass.trips.formatTripDate
import com.raellacerda.developer.cotapass.trips.nightSkyContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ReceiptDetailScreen(model: ReceiptDetailViewModel, trip: TripListItem?, startDeleting: Boolean, onClose: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    BackHandler(enabled = state.isWorking) {}
    LaunchedEffect(model) {
        model.effects.collect { effect ->
            when (effect) {
                ReceiptDetailEffect.Deleted -> onClose()
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    val receipt = state.receipt
    var deleteRequested by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(receipt?.id, startDeleting) {
        if (startDeleting && receipt != null && !deleteRequested) {
            deleteRequested = true
            model.onEvent(ReceiptDetailEvent.RequestDelete)
        }
    }
    val receiptClassification = state.selected ?: receipt?.classification
    var showingDeclaration by rememberSaveable { mutableStateOf(false) }

    Surface(color = colors.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().nightSkyContent().padding(bottom = 4.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.IconButton(onClick = onClose, enabled = !state.isWorking) {
                        Icon(painterResource(R.drawable.ui_back), "Minha viagem")
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(receipt?.merchant ?: "Detalhes da nota", style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                            textAlign = TextAlign.Center)
                        receipt?.let { Text(it.classificationLabel, color = colors.primary,
                            style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center) }
                    }
                    androidx.compose.material3.IconButton(onClick = { model.onEvent(ReceiptDetailEvent.RequestDelete) },
                        enabled = !state.isWorking && receipt != null) {
                        Icon(painterResource(R.drawable.ui_trash), "Excluir nota", tint = colors.error)
                    }
                }
                NightSkyDivider()

                val loadError = state.loadError
                when {
                    state.isLoading -> CircularProgressIndicator()
                    loadError != null -> {
                        TripNotice(loadError, isError = true)
                        TextButton(onClick = { model.onEvent(ReceiptDetailEvent.Retry) }) { Text("Tentar novamente") }
                    }
                    receipt == null -> TripNotice("Nota indisponível.")
                    else -> {
                        if (receipt.hasPhoto) ReceiptDetailPhoto(model, receipt.editorialUsd)
                        Surface(color = colors.surfaceVariant, shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.dp, colors.onSurface.copy(alpha = 0.09f))) {
                            Column {
                                DetailRow("TOTAL DA NOTA", R.drawable.ui_currency) {
                                    Text("${receipt.editorialUsd} USD", style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = colors.onSurface)
                                    if (receipt.currencyCode != "USD") Text("Valor original · ${receipt.amountLabel}", color = colors.primary)
                                    Text(formatTripDate(receipt.purchaseDay), color = colors.onSurfaceVariant)
                                }
                                HorizontalDivider(color = colors.onSurface.copy(alpha = 0.09f))
                                DetailRow("CLASSIFICAÇÃO ALFANDEGÁRIA", R.drawable.ui_shield, warning = true, headingAction = {
                                    Switch(checked = receiptClassification == ReceiptClassification.PERSONAL_USE_EXEMPT,
                                        onCheckedChange = {
                                            model.onEvent(ReceiptDetailEvent.ClassificationChanged(
                                                if (it) ReceiptClassification.PERSONAL_USE_EXEMPT else ReceiptClassification.QUOTA))
                                        },
                                        enabled = !state.isWorking,
                                        modifier = Modifier.semantics { contentDescription = "Alternar classificação alfandegária" },
                                        colors = SwitchDefaults.colors(uncheckedTrackColor = colors.error,
                                            uncheckedThumbColor = colors.background, uncheckedBorderColor = Color.Transparent,
                                            checkedTrackColor = colors.primary, checkedThumbColor = colors.onPrimary))
                                }) {
                                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.background).padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        ReceiptClassification.entries.forEach { classification ->
                                            val selected = receiptClassification == classification
                                            val taxable = classification == ReceiptClassification.QUOTA
                                            val selectedDarkTax = selected && taxable && LocalNightSkyDark.current
                                            Text(if (taxable) "Entra na cota" + (trip?.quotaCard?.limit?.let { " ($it)" } ?: "") else "Item de uso pessoal (Isento)",
                                                textAlign = TextAlign.Center,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selectedDarkTax) Color(0xFFFBECE6) else if (selected && taxable) colors.onErrorContainer else colors.onSurfaceVariant,
                                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                                    .background(if (selected) {
                                                        if (selectedDarkTax) Color(0xFF8C4A32) else if (taxable) colors.background else colors.primaryContainer
                                                    } else Color.Transparent)
                                                    .selectable(selected, enabled = !state.isWorking, role = Role.RadioButton) {
                                                        model.onEvent(ReceiptDetailEvent.ClassificationChanged(classification))
                                                    }.padding(horizontal = 6.dp, vertical = 10.dp))
                                        }
                                    }
                                }
                                HorizontalDivider(color = colors.onSurface.copy(alpha = 0.09f))
                                DetailRow("IMPACTO NO IMPOSTO", R.drawable.ui_currency, warning = true) {
                                    val impact = state.impact
                                    if (impact == null) Text("Impacto indisponível para os valores registrados.")
                                    else {
                                        val tax = if (impact.beforeTax == impact.afterTax) impact.afterTax else "${impact.beforeTax} → ${impact.afterTax}"
                                        Text("Imposto estimado · $tax", color = colors.error, style = MaterialTheme.typography.titleMedium)
                                        val quota = if (impact.beforeUsed == impact.afterUsed) impact.afterUsed else "${impact.beforeUsed} → ${impact.afterUsed}"
                                        Text("Cota utilizada · $quota", color = colors.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        state.message?.let { TripNotice(it) }
                        state.actionError?.let { TripNotice(it, isError = true) }
                    }
                }
            }
            if (receipt != null) {
                Button(onClick = { model.onEvent(ReceiptDetailEvent.Save) }, enabled = !state.isWorking,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 49.dp)) {
                    Text("Salvar alterações na cota")
                }
                if (trip != null) TextButton(onClick = { showingDeclaration = true }, enabled = !state.isWorking,
                    modifier = Modifier.fillMaxWidth()) {
                    Text("↓  Exportar resumo para e-DBV (TXT)")
                }
            }
        }
    }

    if (showingDeclaration && trip != null) {
        val list = viewModel { ReceiptViewModels.list(trip.id, trip.entryMode) }
        val listState by list.state.collectAsStateWithLifecycle()
        DeclarationDialog(listState.declaration(trip), onClose = { showingDeclaration = false })
    }

    if (state.confirmDelete) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = { model.onEvent(ReceiptDetailEvent.CancelDelete) },
            title = { Text("Excluir nota?") },
            text = { Text("A nota e sua foto serão removidas da viagem.") },
            confirmButton = { TextButton(onClick = { model.onEvent(ReceiptDetailEvent.ConfirmDelete) }) { Text("Excluir", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { model.onEvent(ReceiptDetailEvent.CancelDelete) }) { Text("Cancelar") } },
        )
    }
}

private data class DetailPhoto(val loading: Boolean = true, val image: Bitmap? = null)

@Composable
private fun ReceiptDetailPhoto(model: ReceiptDetailViewModel, amount: String) {
    val photo by produceState(DetailPhoto(), model) {
        val bytes = model.loadPhoto()
        value = DetailPhoto(false, bytes?.let { withContext(Dispatchers.Default) { decodeReceiptPreview(it) } })
    }
    val image = photo.image
    when {
        photo.loading -> CircularProgressIndicator()
        image == null -> Text("Foto indisponível.")
        else -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val shape = RoundedCornerShape(topStart = 100.dp, topEnd = 100.dp)
            val colors = MaterialTheme.colorScheme
            Box(Modifier.widthIn(max = 200.dp).fillMaxWidth().height(190.dp).clip(shape)
                .border(2.dp, colors.primary.copy(alpha = 0.22f), shape)) {
                Image(image.asImageBitmap(), "Foto do comprovante salvo", Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    0.45f to Color.Transparent, 1f to Color(0xBC10233E))))
                Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("✓  Comprovante", Modifier.clip(CircleShape).background(colors.primary)
                        .padding(horizontal = 8.dp, vertical = 7.dp), color = colors.onPrimary, style = MaterialTheme.typography.labelSmall)
                    Text(amount, Modifier.clip(CircleShape).background(Color(0xDA10233E)).padding(horizontal = 8.dp, vertical = 4.dp),
                        color = White, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun DetailRow(title: String, icon: Int, warning: Boolean = false,
                      headingAction: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ink = if (warning) colors.error else colors.primary
    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(ink.copy(alpha = 0.17f)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(16.dp), tint = ink)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, letterSpacing = 0.55.sp),
                    color = colors.onSurfaceVariant)
                headingAction?.invoke()
            }
            content()
        }
    }
}
