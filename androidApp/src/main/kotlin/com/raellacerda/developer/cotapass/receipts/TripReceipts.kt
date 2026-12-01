package com.raellacerda.developer.cotapass.receipts

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.ui.QuotaMetric
import com.cotapass.feature.receipts.ui.QuotaSummary
import com.cotapass.feature.receipts.ui.ReceiptFilterMode
import com.cotapass.feature.receipts.ui.TripReceiptsState
import com.cotapass.feature.receipts.ui.TripReceiptsViewModel
import com.cotapass.feature.trips.ui.TripEntryMode
import com.cotapass.feature.trips.ui.TripListItem
import com.raellacerda.developer.cotapass.R
import com.raellacerda.developer.cotapass.trips.LocalNightSkyDark
import com.raellacerda.developer.cotapass.trips.NightSkySearch
import com.raellacerda.developer.cotapass.trips.TripNotice
import com.raellacerda.developer.cotapass.trips.editorialColors
import com.raellacerda.developer.cotapass.trips.formatTripDate
import com.raellacerda.developer.cotapass.trips.tripCardColor
import com.raellacerda.developer.cotapass.trips.tripCardInk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun TripReceipts(
    trip: TripListItem,
    model: TripReceiptsViewModel,
    modifier: Modifier = Modifier,
    onOpenReceipt: (String, Boolean) -> Unit,
    onSwitchTrip: () -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    var showingDeclaration by rememberSaveable { mutableStateOf(false) }
    var newFilter by rememberSaveable { mutableStateOf(false) }

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val quotaCount = state.receipts.count { it.classification == ReceiptClassification.QUOTA }
    LazyColumn(modifier, state = listState, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(
                Modifier.heightIn(min = 36.dp).clip(CircleShape).clickable(onClick = onSwitchTrip).padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val colors = MaterialTheme.colorScheme
                Row(Modifier.clip(CircleShape).background(colors.surfaceVariant).padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(painterResource(R.drawable.ui_compass), null, Modifier.size(14.dp), tint = colors.primary)
                    Text(trip.destination, style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, lineHeight = 14.sp))
                }
            }
        }
        state.quota?.let { quota ->
            item {
                QuotaCard(quota, trip.entryMode, quotaCount) {
                    model.selectMode(ReceiptFilterMode.QUOTA)
                    scope.launch { listState.animateScrollToItem(if (state.quotaError == null) 2 else 3) }
                }
            }
        }
        state.quotaError?.let { error -> item { TripNotice(error, isError = true) } }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
            val cardInk = tripCardInk()
            val colors = MaterialTheme.colorScheme
            val exempt = receipt.classification == ReceiptClassification.PERSONAL_USE_EXEMPT
            val shape = RoundedCornerShape(22.dp)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = if (exempt) tripCardColor() else if (LocalNightSkyDark.current) Color(0xFF172B47) else Color(0xFFDCE8F7),
                contentColor = cardInk, shape = shape, border = BorderStroke(1.dp, cardInk.copy(alpha = 0.10f)),
            ) {
                Box {
                    Column(Modifier.clickable(onClickLabel = "Detalhes da nota") { onOpenReceipt(receipt.id, false) }
                        .semantics { contentDescription = "Detalhes da nota, ${receipt.merchant}" }) {
                        Box(Modifier.fillMaxWidth().height(92.dp).background(
                            Brush.linearGradient(listOf(colors.surfaceVariant, colors.primary.copy(alpha = 0.25f))))) {
                            if (receipt.hasPhoto) ReceiptCardPreview(receipt.id, model)
                            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color(0x3010233E), Color.Transparent, Color(0x5010233E)))))
                        }
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${receipt.merchant} · ${receipt.editorialUsd}", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp))
                            Text(if (receipt.currencyCode == "USD") formatTripDate(receipt.purchaseDay)
                                else "${receipt.amountLabel} · ${formatTripDate(receipt.purchaseDay)}",
                                color = colors.primary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(Modifier.align(Alignment.TopEnd).padding(end = 8.dp, top = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (exempt) "Uso pessoal" else "Tributável",
                            Modifier.clip(CircleShape)
                                .background(if (exempt) colors.primaryContainer else Color(0xFFE5B8A8))
                                .padding(horizontal = 10.dp, vertical = 3.dp),
                            color = if (exempt) colors.onPrimaryContainer else Color(0xFF5E2816), style = MaterialTheme.typography.labelSmall)
                        FilledTonalIconButton(
                            onClick = { onOpenReceipt(receipt.id, true) }, modifier = Modifier.size(38.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color(0xB310233E), contentColor = Color.White),
                        ) { Icon(painterResource(R.drawable.ui_trash), "Excluir nota", Modifier.size(16.dp)) }
                    }
                }
            }
        }
        if (state.quota != null) item {
            TextButton(onClick = { showingDeclaration = true }) { Text("Resumo Declaração e-DBV") }
        }
    }

    if (newFilter) {
        NewReceiptFilterDialog(onClose = { newFilter = false }) { id ->
            model.selectCustom(id)
            newFilter = false
        }
    }
    if (showingDeclaration) {
        DeclarationDialog(state.declaration(trip), onClose = { showingDeclaration = false })
    }
}

@Composable
private fun ReceiptCardPreview(id: String, model: TripReceiptsViewModel) {
    val bitmap by produceState<Bitmap?>(null, model, id) {
        value = model.readPreview(id)?.let { bytes ->
            withContext(Dispatchers.Default) { decodeReceiptPreview(bytes, maxSize = 720) }
        }
    }
    bitmap?.let {
        Image(
            it.asImageBitmap(), contentDescription = null,
            modifier = Modifier.fillMaxWidth().height(92.dp), contentScale = ContentScale.Crop,
        )
    }
}

@Composable
private fun QuotaCard(summary: QuotaSummary, mode: TripEntryMode, quotaCount: Int, onInspect: () -> Unit) {
    val editorial = editorialColors()
    val colors = MaterialTheme.colorScheme
    val dark = LocalNightSkyDark.current
    val supportInk = if (dark) Color(0xFFB8D2F2) else Color(0xFF2B486E)
    val border = colors.primary.copy(alpha = if (dark) 0.25f else 0.15f)
    var showingValues by rememberSaveable { mutableStateOf(false) }
    val used = summary.amounts.firstOrNull { it.metric == QuotaMetric.USED }
    val limit = summary.amounts.firstOrNull { it.metric == QuotaMetric.LIMIT }
    val tax = summary.amounts.firstOrNull { it.metric == QuotaMetric.TAX }
    val excess = summary.amounts.firstOrNull { it.metric == QuotaMetric.EXCESS }
    val available = summary.amounts.firstOrNull { it.metric == QuotaMetric.AVAILABLE }
    val shape = RoundedCornerShape(24.dp)
    val label = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.sp)
    Column(
        Modifier.fillMaxWidth().clip(shape).border(1.dp, border, shape)
            .background(Brush.linearGradient(listOf(editorial.quotaStart, editorial.quotaMiddle, editorial.quotaEnd))).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (mode == TripEntryMode.AIR) "COTA AÉREA UTILIZADA" else "COTA TERRESTRE UTILIZADA",
                    color = if (dark) colors.primary else editorial.quotaInk, style = label.copy(letterSpacing = 0.65.sp))
                limit?.let { Text("Limite: ${it.editorialUsd}", color = supportInk, style = label) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                used?.let { Text(it.editorialUsd, color = editorial.quotaInk, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 31.sp, lineHeight = 34.sp), modifier = Modifier.alignByBaseline()) }
                limit?.let { Text("/ ${it.editorialUsd} USD", color = supportInk, style = label.copy(fontSize = 12.5.sp), modifier = Modifier.alignByBaseline()) }
            }
            used?.converted?.let { Text("Equivalente a $it", color = supportInk, style = label) }
        }
        val progress by androidx.compose.animation.core.animateFloatAsState(summary.progress.toFloat(),
            animationSpec = androidx.compose.animation.core.tween(500), label = "Proporção da cota usada")
        val track = CircleShape
        val transition = when {
            summary.hasExcess -> if (dark) Color(0xFFE5B8A8) else Color(0xFF8C4A32)
            summary.alert != null -> if (dark) Color(0xFFE5C17B) else Color(0xFFB87D2B)
            else -> colors.primary
        }
        Box(Modifier.fillMaxWidth().height(12.dp).clip(track).background(editorial.quotaInk.copy(alpha = 0.12f))
            .semantics {
                contentDescription = "Proporção da cota usada"
                progressBarRangeInfo = ProgressBarRangeInfo(summary.progress.toFloat(), 0f..1f)
            }) {
            Box(Modifier.fillMaxWidth(progress).fillMaxHeight().clip(track)
                .background(Brush.horizontalGradient(listOf(colors.primary, if (summary.hasExcess) Color(0xFF1B365D) else colors.primary, transition))))
        }
        if (summary.hasExcess || summary.alert != null) {
            val warningInk = if (summary.hasExcess) {
                if (dark) Color(0xFFFBECE6) else Color(0xFF5E2816)
            } else if (dark) Color(0xFFF4D9A0) else Color(0xFF593809)
            val warningBackground = if (summary.hasExcess) {
                if (dark) Color(0xFF75402D) else Color(0xFFE5B8A8)
            } else if (dark) Color(0xFF3A2E16) else Color(0xFFF4E7C5)
            Surface(shape = RoundedCornerShape(16.dp), color = warningBackground, contentColor = warningInk,
                border = BorderStroke(1.dp, warningInk.copy(alpha = 0.25f))) {
                Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(painterResource(R.drawable.ui_alert), null, Modifier.size(16.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(if (summary.hasExcess) "Cota excedida em ${excess?.editorialUsd.orEmpty()}" else summary.alert.orEmpty(),
                                style = MaterialTheme.typography.labelLarge)
                            Text(if (summary.hasExcess) "Revise ou reclassifique itens de uso pessoal para reduzir o imposto."
                                else "Restam ${available?.editorialUsd.orEmpty()} antes da alíquota de 50%.", style = label)
                        }
                    }
                    if (summary.hasExcess) {
                        val buttonInk = if (dark) colors.onPrimary else Color.White
                        Box(Modifier.fillMaxWidth().heightIn(min = 40.dp).clickable(role = Role.Button, onClick = onInspect),
                            contentAlignment = Alignment.Center) {
                            Row(Modifier.fillMaxWidth().clip(CircleShape)
                                .background(if (dark) Color(0xFFE5B8A8) else Color(0xFF5E2816))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(painterResource(R.drawable.ui_eye), null, Modifier.size(14.dp), tint = buttonInk)
                                Text("Inspecionar itens na cota ($quotaCount)", style = label, color = buttonInk)
                            }
                        }
                    }
                }
            }
        } else if (available != null) {
            Text("✓  Na cota • Restam ${available.editorialUsd}",
                Modifier.clip(CircleShape).background(colors.background.copy(alpha = 0.86f)).padding(horizontal = 12.dp, vertical = 6.dp),
                color = colors.primary, style = label)
        }
        if (tax != null) {
            Surface(shape = RoundedCornerShape(16.dp), color = colors.background.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, border), modifier = Modifier.fillMaxWidth(),
                onClick = { showingValues = !showingValues }) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (showingValues) "Ocultar detalhamento" else "Ver detalhamento", color = colors.primary, style = MaterialTheme.typography.labelMedium)
                    Text("Imposto estimado (50% sobre o excedente):", color = supportInk, style = label)
                    Text(
                        if (summary.hasExcess) listOfNotNull(tax.editorialUsd, tax.converted?.let { "(~$it)" }).joinToString(" ")
                        else "${tax.editorialUsd} (Isento de imposto)",
                        color = if (summary.hasExcess) colors.error else colors.primary,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                    )
                }
            }
        }
        if (showingValues) {
            summary.amounts.filterNot { it.metric in listOf(QuotaMetric.USED, QuotaMetric.LIMIT, QuotaMetric.TAX) }.forEach { amount ->
                Text("${amount.label} · ${listOfNotNull(amount.usd, amount.converted).joinToString(" · ")}", color = editorial.quotaInk, style = label)
            }
            summary.exchangeNote?.let { note ->
                val date = summary.referenceDay?.let { " · ${formatTripDate(it)}" }.orEmpty()
                Text(note + date, color = editorial.quotaInk, style = label)
            }
            summary.exchangeUpdatedAt?.let { Text("Última atualização · $it", color = editorial.quotaInk, style = label) }
        }
    }
}

@Composable
private fun ReceiptFilters(state: TripReceiptsState, model: TripReceiptsViewModel, onNewFilter: () -> Unit) {
    NightSkySearch(state.query, model::search, "Buscar nota por loja ou item…")
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReceiptFilterMode.entries.forEach { mode ->
            val label = when (mode) {
                ReceiptFilterMode.ALL -> "Todas (${state.receipts.size})"
                ReceiptFilterMode.QUOTA -> "Na Cota (${state.receipts.count { it.classification == ReceiptClassification.QUOTA }})"
                ReceiptFilterMode.PERSONAL -> "Uso Pessoal / Isentos (${state.receipts.count { it.classification == ReceiptClassification.PERSONAL_USE_EXEMPT }})"
            }
            ReceiptChip(label, state.activeFilterId == null && state.filterMode == mode) { model.selectMode(mode) }
        }
        state.savedFilters.forEach { filter ->
            ReceiptChip(filter.name, state.activeFilterId == filter.id) { model.selectCustom(filter.id) }
        }
        FilledTonalIconButton(onClick = onNewFilter, modifier = Modifier.size(40.dp)) {
            Icon(painterResource(R.drawable.ui_plus), "Novo filtro personalizado", Modifier.size(16.dp))
        }
    }
    state.activeFilter?.let { filter ->
        var confirm by rememberSaveable(filter.id) { mutableStateOf(false) }
        TextButton(onClick = { confirm = true }) { Text("Remover filtro") }
        if (confirm) AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
            onDismissRequest = { confirm = false },
            title = { Text("Remover filtro?") }, text = { Text(filter.name) },
            confirmButton = { TextButton(onClick = { confirm = false; model.deleteFilter(filter.id) }) { Text("Remover", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancelar") } },
        )
    }
    state.filterError?.let { TripNotice(it, isError = true) }
}

@Composable
private fun ReceiptChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.heightIn(min = 48.dp).selectable(selected, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, Modifier.clip(CircleShape).background(if (selected) colors.primary else colors.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, lineHeight = 16.sp, letterSpacing = 0.sp),
            color = if (selected) colors.onPrimary else colors.onSurfaceVariant)
    }
}
