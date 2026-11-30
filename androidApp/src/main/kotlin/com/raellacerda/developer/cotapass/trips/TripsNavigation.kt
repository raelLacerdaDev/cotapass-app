package com.raellacerda.developer.cotapass.trips

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.cotapass.feature.receipts.ui.ReceiptViewModels
import com.cotapass.feature.settings.domain.DefaultEntryMode
import com.cotapass.feature.settings.ui.SettingsViewModel
import com.cotapass.feature.settings.ui.SettingsViewModels
import com.cotapass.feature.trips.ui.TripEntryMode
import com.cotapass.feature.trips.ui.TripsViewModels
import com.raellacerda.developer.cotapass.receipts.ReceiptDetailScreen
import com.raellacerda.developer.cotapass.receipts.ReceiptScannerScreen
import com.raellacerda.developer.cotapass.settings.CustomsGuideScreen
import com.raellacerda.developer.cotapass.settings.CurrencySettingsDialog
import com.raellacerda.developer.cotapass.settings.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable
private data object TripsHome : NavKey

@Serializable
private data class NewTrip(val defaultLand: Boolean = false) : NavKey

@Serializable
private data class SelectedTrip(val id: String) : NavKey

@Serializable
private data object EmptySummary : NavKey

@Serializable
private data class ReceiptScanner(val tripId: String, val currency: String, val today: Long) : NavKey

@Serializable
private data class ReceiptDetail(val tripId: String, val receiptId: String, val mode: TripEntryMode, val deleting: Boolean = false) : NavKey

@Serializable
private data object CustomsGuide : NavKey

@Serializable
private data object Settings : NavKey

@Serializable
private data object CurrencySettings : NavKey

@Composable
internal fun TripsNavigation(settings: SettingsViewModel) {
    val backStack = rememberNavBackStack(TripsHome)
    val trips = viewModel { TripsViewModels.list() }
    val tripsState by trips.state.collectAsStateWithLifecycle()
    var activeTripId by rememberSaveable { mutableStateOf<String?>(null) }
    val settingsState by settings.state.collectAsStateWithLifecycle()

    fun close(route: NavKey) {
        if (backStack.lastOrNull() == route) backStack.removeAt(backStack.lastIndex)
    }

    fun select(destination: MainDestination) {
        val target = when (destination) {
            MainDestination.TRIPS -> TripsHome
            MainDestination.SETTINGS -> Settings
            MainDestination.SUMMARY -> {
                val id = tripsState.trips.firstOrNull { it.id == activeTripId }?.id
                    ?: tripsState.trips.firstOrNull()?.id
                if (id == null) EmptySummary else SelectedTrip(id)
            }
        }
        if (target == backStack.lastOrNull()) return
        while (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
        if (target != TripsHome) backStack.add(target)
    }

    val selected = when (backStack.lastOrNull()) {
        TripsHome, is NewTrip -> MainDestination.TRIPS
        is SelectedTrip, EmptySummary -> MainDestination.SUMMARY
        Settings, CurrencySettings, CustomsGuide -> MainDestination.SETTINGS
        else -> null
    }
    Column(Modifier.fillMaxSize()) {
        NavDisplay(
            modifier = Modifier.weight(1f),
            backStack = backStack,
            onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
            sceneStrategies = listOf(NightSkySheetStrategy),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
            ),
            entryProvider = entryProvider {
                entry<TripsHome> {
                    TripsScreen(
                        model = trips,
                        canCreate = !settingsState.isLoading,
                        activeTripId = activeTripId,
                        onCreate = {
                            val current = settings.state.value
                            if (backStack.lastOrNull() == TripsHome && !current.isLoading) {
                                backStack.add(NewTrip(current.preferences.defaultEntryMode == DefaultEntryMode.LAND))
                            }
                        },
                        onSelect = { id ->
                            if (backStack.lastOrNull() == TripsHome) {
                                activeTripId = id
                                backStack.add(SelectedTrip(id))
                            }
                        },
                    )
                }
                entry<NewTrip>(metadata = NightSkySheetStrategy.metadata) { route ->
                    NewTripDialog(
                        model = viewModel {
                            TripsViewModels.form(if (route.defaultLand) TripEntryMode.LAND else TripEntryMode.AIR)
                        },
                        onCancel = { close(route) },
                        onSaved = { id ->
                            if (backStack.lastOrNull() == route) {
                                activeTripId = id
                                backStack[backStack.lastIndex] = SelectedTrip(id)
                            }
                        },
                    )
                }
                entry<EmptySummary> {
                    LaunchedEffect(tripsState.trips) {
                        if (tripsState.trips.isNotEmpty() && backStack.lastOrNull() == EmptySummary) {
                            select(MainDestination.SUMMARY)
                        }
                    }
                    EmptySummaryScreen { select(MainDestination.TRIPS) }
                }
                entry<SelectedTrip> { route ->
                    SelectedTripScreen(
                        id = route.id,
                        model = viewModel { TripsViewModels.list() },
                        onBack = { close(route) },
                        onOpenReceipt = { id, mode, deleting ->
                            if (backStack.lastOrNull() == route) backStack.add(ReceiptDetail(route.id, id, mode, deleting))
                        },
                        onAddReceipt = { currency ->
                            if (backStack.lastOrNull() == route) {
                                backStack.add(ReceiptScanner(route.id, currency, todayEpochDay()))
                            }
                        },
                    )
                }
                entry<ReceiptScanner> { route ->
                    ReceiptScannerScreen(
                        model = viewModel { ReceiptViewModels.scanner(route.tripId, route.currency, route.today) },
                        destination = tripsState.trips.firstOrNull { it.id == route.tripId }?.destination,
                        currency = route.currency,
                        onClose = { close(route) },
                    )
                }
                entry<ReceiptDetail> { route ->
                    ReceiptDetailScreen(
                        model = viewModel { ReceiptViewModels.detail(route.tripId, route.receiptId, route.mode) },
                        trip = tripsState.trips.firstOrNull { it.id == route.tripId },
                        startDeleting = route.deleting,
                        onClose = { close(route) },
                    )
                }
                entry<CustomsGuide>(metadata = NightSkySheetStrategy.metadata) { CustomsGuideScreen(onBack = { close(CustomsGuide) }) }
                entry<Settings> {
                    SettingsScreen(
                        model = settings,
                        onGuide = { if (backStack.lastOrNull() == Settings) backStack.add(CustomsGuide) },
                        onExchange = { if (backStack.lastOrNull() == Settings) backStack.add(CurrencySettings) },
                    )
                }
                entry<CurrencySettings>(metadata = NightSkySheetStrategy.metadata) {
                    CurrencySettingsDialog(
                        model = viewModel { SettingsViewModels.currency() },
                        onClose = { close(CurrencySettings) },
                    )
                }
            },
        )
        selected?.let { PrimaryNavigation(it, ::select) }
    }
}
