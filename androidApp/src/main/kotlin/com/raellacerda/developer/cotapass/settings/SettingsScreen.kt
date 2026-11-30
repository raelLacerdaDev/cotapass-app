package com.raellacerda.developer.cotapass.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cotapass.feature.settings.domain.AppTheme
import com.cotapass.feature.settings.domain.DefaultEntryMode
import com.cotapass.feature.settings.ui.PtaxRefreshStatus
import com.cotapass.feature.settings.ui.SettingsState
import com.cotapass.feature.settings.ui.SettingsViewModel
import com.raellacerda.developer.cotapass.R
import com.raellacerda.developer.cotapass.trips.LocalNightSkyDark
import com.raellacerda.developer.cotapass.trips.NightSkyDivider
import com.raellacerda.developer.cotapass.trips.PickTripDate
import com.raellacerda.developer.cotapass.trips.TripNotice
import com.raellacerda.developer.cotapass.trips.formatTripDate
import com.raellacerda.developer.cotapass.trips.nightSkyContent
import com.raellacerda.developer.cotapass.trips.primaryScreenInsets

@Composable
internal fun SettingsScreen(model: SettingsViewModel, onExchange: () -> Unit, onGuide: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    val preferences = state.preferences

    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().primaryScreenInsets().verticalScroll(rememberScrollState()).nightSkyContent().padding(top = 5.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Ajustes", style = MaterialTheme.typography.headlineMedium)
                Text("Preferências de câmbio, aparência e cotas", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            NightSkyDivider()
            state.writeError?.let { TripNotice(it, isError = true) }
            when {
                state.isLoading -> CircularProgressIndicator()
                state.loadError != null -> {
                    TripNotice(requireNotNull(state.loadError), isError = true)
                    TextButton(onClick = model::retry) { Text("Tentar novamente") }
                }
                else -> {
                    val colors = MaterialTheme.colorScheme
                    val dark = LocalNightSkyDark.current
                    val rate = preferences.officialPtax?.rateText ?: preferences.manualPtax?.rateText
                    SettingSection("MOEDA & CÂMBIO") {
                        SettingRow("Moeda Padrão & PTAX",
                            preferences.displayCurrency.code + (rate?.let { " • PTAX R$ $it" } ?: ""),
                            icon = R.drawable.ui_globe, ink = colors.primary, onClick = onExchange) {
                            Icon(painterResource(R.drawable.ui_chevron), null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                        }
                    }
                    SettingSection("APARÊNCIA") {
                        SettingRow("Modo Escuro", if (dark) "Tema escuro ativo" else "Tema claro ativo",
                            icon = if (dark) R.drawable.ui_moon else R.drawable.ui_sun, ink = colors.primary) {
                            SettingToggle(dark, "Modo Escuro", enabled = !state.isUpdating) {
                                model.setTheme(if (it) AppTheme.DARK else AppTheme.LIGHT)
                            }
                        }
                    }
                    SettingSection("PADRÕES DE VIAGEM & ALERTAS") {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("Modalidade Padrão (Nova Viagem)", style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 17.sp), color = colors.onSurface)
                            Text("Limite pré-selecionado ao criar viagem", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.background).padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                DefaultEntryMode.entries.forEach { mode ->
                                    val selected = preferences.defaultEntryMode == mode
                                    Row(Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                        .background(if (selected) colors.primary.copy(alpha = 0.17f) else Color.Transparent)
                                        .selectable(selected, enabled = !state.isUpdating, role = Role.RadioButton) { model.setDefaultEntryMode(mode) }
                                        .padding(horizontal = 6.dp, vertical = 9.dp),
                                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                        Icon(painterResource(if (mode == DefaultEntryMode.AIR) R.drawable.ui_plane else R.drawable.ui_truck),
                                            null, Modifier.size(14.dp), tint = if (selected) colors.primary else colors.onSurfaceVariant)
                                        Text(if (mode == DefaultEntryMode.AIR) "Aérea ($1.000)" else "Terrestre ($500)",
                                            Modifier.padding(start = 4.dp), color = if (selected) colors.primary else colors.onSurfaceVariant,
                                            style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = colors.onSurface.copy(alpha = 0.09f))
                        SettingRow("Alertas de Cota (80%)", "Aviso preventivo visível no Resumo",
                            icon = R.drawable.ui_alert, ink = if (dark) Color(0xFFE5C17B) else Color(0xFF8A5A12)) {
                            SettingToggle(preferences.quotaAlertEnabled, "Alerta aos 80% da cota", enabled = !state.isUpdating,
                                onCheckedChange = model::setQuotaAlertEnabled)
                        }
                    }
                    SettingSection("ALFÂNDEGA & RECEITA FEDERAL") {
                        SettingRow("Guia e Regras da Alfândega", "Cotas, itens pessoais, recibos e e-DBV",
                            icon = R.drawable.ui_book, ink = colors.error, onClick = onGuide) {
                            Icon(painterResource(R.drawable.ui_chevron), null, Modifier.size(16.dp), tint = colors.onSurfaceVariant)
                        }
                    }
                    var showingOfficialPtax by rememberSaveable { mutableStateOf(false) }
                    TextButton(onClick = { showingOfficialPtax = !showingOfficialPtax }) {
                        Text(if (showingOfficialPtax) "Ocultar PTAX oficial" else "Ver PTAX oficial")
                    }
                    if (showingOfficialPtax) OfficialPtaxSettings(state, model)
                    if (preferences.theme != AppTheme.SYSTEM) TextButton(onClick = { model.setTheme(AppTheme.SYSTEM) }, enabled = !state.isUpdating) {
                        Text("Usar tema do sistema")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(title, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp, letterSpacing = 0.45.sp),
            color = colors.onSurfaceVariant)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.surfaceVariant, shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, colors.onSurface.copy(alpha = 0.09f)),
        ) { Column(content = content) }
    }
}

@Composable
private fun SettingRow(title: String, detail: String, icon: Int, ink: Color, onClick: (() -> Unit)? = null,
                       trailing: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onClick))
            .padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(ink.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(16.dp), tint = ink)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, lineHeight = 17.sp), color = colors.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.sp), color = if (onClick != null && icon == R.drawable.ui_globe) colors.primary else colors.onSurfaceVariant)
        }
        trailing()
    }
}

@Composable
private fun SettingToggle(checked: Boolean, label: String, enabled: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Switch(checked, onCheckedChange, enabled = enabled,
        modifier = Modifier.semantics { contentDescription = label },
        colors = SwitchDefaults.colors(checkedTrackColor = colors.primary, checkedThumbColor = colors.onPrimary,
            uncheckedThumbColor = colors.background, uncheckedTrackColor = colors.onSurfaceVariant.copy(alpha = 0.40f),
            uncheckedBorderColor = Color.Transparent),
    )
}

@Composable
private fun OfficialPtaxSettings(state: SettingsState, model: SettingsViewModel) {
    var requestedDay by rememberSaveable { mutableLongStateOf(model.ptaxTodayEpochDay()) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val refreshing = state.ptaxStatus == PtaxRefreshStatus.REFRESHING

    Text("PTAX oficial USD/BRL", style = MaterialTheme.typography.titleMedium)
    val quote = state.preferences.officialPtax
    if (quote == null) {
        Text("Nenhuma cotação oficial salva.")
    } else {
        Text("US$ 1 = R$ ${quote.rateText} · Banco Central do Brasil")
        Text("Boletim de fechamento · ${formatTripDate(quote.referenceEpochDay)}")
        Text("Última atualização · ${quote.updatedAtText}")
    }
    OutlinedButton(
        onClick = { pickingDate = true },
        enabled = !refreshing,
        modifier = Modifier.fillMaxWidth(),
    ) { Text("Data da consulta · ${formatTripDate(requestedDay)}") }
    Button(
        onClick = { model.refreshPtax(requestedDay) },
        enabled = !refreshing,
        modifier = Modifier.fillMaxWidth(),
    ) { Text(if (refreshing) "Consultando PTAX…" else "Atualizar PTAX") }
    state.ptaxMessage?.let { TripNotice(it, isError = state.ptaxStatus.isError) }

    if (pickingDate) {
        PickTripDate(
            initialDay = requestedDay,
            onDismiss = { pickingDate = false },
            onChoose = { day ->
                requestedDay = day
                pickingDate = false
            },
        )
    }
}
