package com.raellacerda.developer.cotapass.trips

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cotapass.feature.receipts.ui.ReceiptViewModels
import com.cotapass.feature.trips.ui.TripCover
import com.cotapass.feature.trips.ui.TripEntryMode
import com.cotapass.feature.trips.ui.TripListItem
import com.cotapass.feature.trips.ui.TripsListViewModel
import com.raellacerda.developer.cotapass.R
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
    canCreate: Boolean,
    activeTripId: String?,
    onSelect: (String) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingDelete = state.trips.firstOrNull { it.id == pendingDeleteId }

    Surface(color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().primaryScreenInsets().nightSkyContent(),
            contentPadding = PaddingValues(top = 5.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Minhas Viagens", style = MaterialTheme.typography.headlineMedium.copy(fontSize = 25.sp, letterSpacing = (-0.4).sp))
                        Text("Controle de cotas e compras internacionais", color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, lineHeight = 16.sp))
                    }
                    Button(onClick = onCreate, enabled = canCreate, contentPadding = PaddingValues(horizontal = 12.dp)) {
                        Icon(painterResource(R.drawable.ui_plus), contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Nova viagem", style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, letterSpacing = 0.sp))
                    }
                }
            }
            item { NightSkyDivider() }
            item {
                NightSkySearch(state.query, model::search, "Buscar viagem por título ou destino…")
                state.deleteError?.let { TripNotice(it, isError = true) }
            }
            when {
                state.isLoading -> item {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                state.loadError != null -> item {
                    TripNotice(requireNotNull(state.loadError), isError = true)
                    TextButton(onClick = model::retry) { Text("Tentar novamente") }
                }
                state.trips.isEmpty() -> item { TripNotice("Nenhuma viagem cadastrada.") }
                state.visibleTrips.isEmpty() -> item {
                    Text("Nenhuma viagem encontrada.")
                    TextButton(onClick = { model.search("") }) { Text("Limpar busca") }
                }
                else -> items(state.visibleTrips, key = { it.id }) { trip ->
                    TripCard(
                        trip = trip,
                        selected = trip.id == (activeTripId ?: state.trips.firstOrNull()?.id),
                        onSelect = { onSelect(trip.id) },
                        onDelete = { pendingDeleteId = trip.id },
                        canDelete = state.deletingId == null,
                    )
                }
            }
        }
    }

    if (pendingDelete != null) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surface,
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
private fun TripCard(trip: TripListItem, selected: Boolean, onSelect: () -> Unit, onDelete: () -> Unit, canDelete: Boolean) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalNightSkyDark.current
    val shape = RoundedCornerShape(22.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = if (selected) (if (dark) Color(0xFF172B47) else Color(0xFFDCE8F7)) else tripCardColor(),
        contentColor = tripCardInk(),
        border = androidx.compose.foundation.BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.onSurface.copy(alpha = 0.09f)),
    ) {
        Column {
            Box {
                TripCoverHeader(trip, onSelect)
                Row(Modifier.align(Alignment.TopStart).fillMaxWidth().padding(horizontal = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    val status = when {
                        todayEpochDay() < trip.startsOnEpochDay -> "Planejada"
                        trip.endsOnEpochDay?.let { todayEpochDay() > it } == true -> "Concluída"
                        else -> "Em andamento"
                    }
                    val ongoing = status == "Em andamento"
                    Text(status, Modifier.clip(RoundedCornerShape(24.dp)).background(
                        if (ongoing) colors.primary else colors.background.copy(alpha = 0.92f))
                        .padding(horizontal = 10.dp, vertical = 5.dp), color = if (ongoing) colors.onPrimary else colors.primary, style = MaterialTheme.typography.labelSmall)
                    Spacer(Modifier.weight(1f))
                    if (selected) Text("Selecionada", Modifier.clip(RoundedCornerShape(24.dp)).background(Color(0xDF10233E))
                        .padding(horizontal = 8.dp, vertical = 4.dp), color = Color.White, style = MaterialTheme.typography.labelSmall)
                    FilledTonalIconButton(
                        onClick = onDelete, enabled = canDelete, modifier = Modifier.size(40.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = Color(0xD910233E), contentColor = Color.White),
                    ) { Icon(painterResource(R.drawable.ui_trash), contentDescription = "Excluir viagem") }
                }
            }
            Row(Modifier.fillMaxWidth().clickable(onClick = onSelect).padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                TripQuotaRing(trip)
                trip.quotaCard?.let { quota ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${quota.used} / ${quota.limit}", style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, letterSpacing = 0.sp))
                            Text(if (trip.quotaExceeded) "+${quota.remainder} exc." else "Resta ${quota.remainder}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp), color = if (trip.quotaExceeded) colors.error else colors.primary)
                        }
                        quota.convertedUsed?.let { amount ->
                            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Total: $amount", style = MaterialTheme.typography.labelSmall)
                                if (trip.quotaExceeded) Text("Imp: ${quota.convertedTax.orEmpty()}", style = MaterialTheme.typography.labelSmall, color = colors.error)
                            }
                        }
                        Text(if (trip.quotaExceeded) "● Cota   ● Excedente tributável" else "● Cota   ● Isento livre",
                            style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun TripQuotaRing(trip: TripListItem) {
    val colors = MaterialTheme.colorScheme
    val split = (trip.quotaCard?.excessFraction ?: 0.0).toFloat()
    val ratio by androidx.compose.animation.core.animateFloatAsState(trip.quotaProgress.toFloat(),
        animationSpec = androidx.compose.animation.core.tween(500), label = "Cota usada")
    Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(46.dp).semantics { contentDescription = "Proporção da cota usada" }) {
            val stroke = Stroke(5.dp.toPx(), cap = StrokeCap.Round)
            drawArc(colors.onSurface.copy(alpha = 0.14f), 0f, 360f, false, style = stroke)
            val usedAngle = 360f * ratio * (1 - split)
            if (usedAngle > 0f) drawArc(colors.primary, -90f, usedAngle, false, style = stroke)
            if (split > 0f) drawArc(colors.error, -90f + usedAngle, 360f * ratio * split, false, style = stroke)
        }
        Text(trip.quotaProgressLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun TripCoverHeader(trip: TripListItem, onSelect: () -> Unit) {
    val coverId = when (trip.coverArt) {
        TripCover.ORLANDO -> R.drawable.trip_orlando
        TripCover.EUROPE -> R.drawable.trip_europe
        TripCover.PARAGUAY -> R.drawable.trip_paraguay
        null -> null
    }
    Box(
        Modifier.fillMaxWidth().heightIn(min = 98.dp)
            .clickable(role = Role.Button, onClick = onSelect)
            .semantics { contentDescription = "Abrir viagem" },
        contentAlignment = Alignment.BottomStart,
    ) {
        if (coverId != null) {
            Image(
                painterResource(coverId), contentDescription = null,
                modifier = Modifier.matchParentSize(), contentScale = ContentScale.Crop,
            )
        }
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    if (coverId == null) listOf(Color(0xFF355D8A), Color(0xFF142947))
                    else listOf(Color.Transparent, Color(0xE610233E)),
                ),
            ),
        )
        Row(Modifier.fillMaxWidth().padding(start = 14.dp, top = 46.dp, end = 15.dp, bottom = 10.dp),
            verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(trip.destination, color = Color.White, style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, lineHeight = 23.sp))
                Text("${tripCardMonth(trip.startsOnEpochDay)} • Via ${trip.entryMode.label} (${trip.quotaCard?.limit.orEmpty()})", color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
            Icon(painterResource(R.drawable.ui_chevron), contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

private fun tripCardMonth(day: Long): String {
    val formatter = java.text.SimpleDateFormat("MMM yyyy", Locale.forLanguageTag("pt-BR"))
    formatter.timeZone = TimeZone.getTimeZone("UTC")
    return formatter.format(Date(day * MILLIS_PER_DAY)).replace(".", "").replaceFirstChar { it.uppercase() }
}

@Composable
internal fun NightSkySearch(value: String, onValueChange: (String) -> Unit, label: String) {
    val colors = MaterialTheme.colorScheme
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface, fontSize = 12.5.sp),
        cursorBrush = SolidColor(colors.primary),
        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        decorationBox = { field ->
            Row(
                Modifier.fillMaxWidth().defaultMinSize(minHeight = 40.dp).clip(RoundedCornerShape(28.dp))
                    .background(colors.surfaceVariant).border(1.dp, colors.onSurface.copy(alpha = 0.12f), RoundedCornerShape(28.dp))
                    .padding(start = 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(painterResource(R.drawable.ui_search), null, Modifier.size(16.dp), tint = colors.primary)
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(label, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    field()
                }
                if (value.isNotEmpty()) androidx.compose.material3.IconButton(onClick = { onValueChange("") }, modifier = Modifier.size(36.dp)) {
                    Text("×", style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.semantics { contentDescription = "Limpar busca" })
                }
            }
        },
    )
}

@Composable
internal fun EmptySummaryScreen(onTrips: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().primaryScreenInsets().nightSkyContent().padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Minha Viagem", style = MaterialTheme.typography.headlineMedium)
            TripNotice("Crie ou abra uma viagem para acompanhar a cota.")
            Button(onClick = onTrips) { Text("Ver viagens") }
        }
    }
}

@Composable
internal fun SelectedTripScreen(
    id: String,
    model: TripsListViewModel,
    onBack: () -> Unit,
    onAddReceipt: (String) -> Unit,
    onOpenReceipt: (String, TripEntryMode, Boolean) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    val trip = state.trips.firstOrNull { it.id == id }
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().primaryScreenInsets().nightSkyContent().padding(top = 5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ui_back), contentDescription = "Voltar para Minhas Viagens")
                }
                Text("Minha Viagem", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                if (trip != null) {
                    FilledTonalIconButton(onClick = { onAddReceipt(trip.currencyCode) }, modifier = Modifier.size(48.dp)) {
                        Icon(painterResource(R.drawable.ui_scan), contentDescription = "Adicionar nota")
                    }
                }
            }
            when {
                state.isLoading -> CircularProgressIndicator()
                state.loadError != null -> {
                    TripNotice(requireNotNull(state.loadError), isError = true)
                    TextButton(onClick = model::retry) { Text("Tentar novamente") }
                }
                trip == null -> TripNotice("Viagem indisponível.")
                else -> {
                    val receipts = viewModel { ReceiptViewModels.list(id, trip.entryMode) }
                    TripReceipts(
                        trip, receipts, Modifier.weight(1f),
                        onOpenReceipt = { receipt, deleting -> onOpenReceipt(receipt, trip.entryMode, deleting) },
                        onSwitchTrip = onBack,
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
