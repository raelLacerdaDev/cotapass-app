package com.raellacerda.developer.cotapass.trips

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.DialogSceneStrategy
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
private data class ReceiptScanner(val tripId: String, val currency: String, val today: Long) : NavKey

@Serializable
private data class ReceiptDetail(val tripId: String, val receiptId: String, val mode: TripEntryMode) : NavKey

@Serializable
private data object CustomsGuide : NavKey

@Serializable
private data object Settings : NavKey

@Serializable
private data object CurrencySettings : NavKey

@Composable
internal fun TripsNavigation(settings: SettingsViewModel) {
    val backStack = rememberNavBackStack(TripsHome)
    val dialogStrategy = remember { DialogSceneStrategy<NavKey>() }
    val settingsState by settings.state.collectAsStateWithLifecycle()
    val dialogMetadata = DialogSceneStrategy.dialog(
        DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    )

    fun close(route: NavKey) {
        if (backStack.lastOrNull() == route) backStack.removeAt(backStack.lastIndex)
    }

    NavDisplay(
        backStack = backStack,
        onBack = { if (backStack.size > 1) backStack.removeAt(backStack.lastIndex) },
        sceneStrategies = listOf(dialogStrategy),
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            entry<TripsHome> {
                TripsScreen(
                    model = viewModel { TripsViewModels.list() },
                    canCreate = !settingsState.isLoading,
                    onCreate = {
                        val current = settings.state.value
                        if (backStack.lastOrNull() == TripsHome && !current.isLoading) {
                            backStack.add(NewTrip(current.preferences.defaultEntryMode == DefaultEntryMode.LAND))
                        }
                    },
                    onSettings = { if (backStack.lastOrNull() == TripsHome) backStack.add(Settings) },
                    onSelect = { id ->
                        if (backStack.lastOrNull() == TripsHome) backStack.add(SelectedTrip(id))
                    },
                )
            }
            entry<NewTrip>(metadata = dialogMetadata) { route ->
                NewTripDialog(
                    model = viewModel {
                        TripsViewModels.form(if (route.defaultLand) TripEntryMode.LAND else TripEntryMode.AIR)
                    },
                    onCancel = { close(route) },
                    onSaved = { id ->
                        if (backStack.lastOrNull() == route) {
                            backStack[backStack.lastIndex] = SelectedTrip(id)
                        }
                    },
                )
            }
            entry<SelectedTrip> { route ->
                SelectedTripScreen(
                    id = route.id,
                    model = viewModel { TripsViewModels.list() },
                    onBack = { close(route) },
                    onOpenReceipt = { id, mode ->
                        if (backStack.lastOrNull() == route) backStack.add(ReceiptDetail(route.id, id, mode))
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
                    onClose = { close(route) },
                )
            }
            entry<ReceiptDetail> { route ->
                ReceiptDetailScreen(
                    model = viewModel { ReceiptViewModels.detail(route.tripId, route.receiptId, route.mode) },
                    onClose = { close(route) },
                )
            }
            entry<CustomsGuide> { CustomsGuideScreen(onBack = { close(CustomsGuide) }) }
            entry<Settings> {
                SettingsScreen(
                    model = settings,
                    onBack = { close(Settings) },
                    onGuide = { if (backStack.lastOrNull() == Settings) backStack.add(CustomsGuide) },
                    onExchange = { if (backStack.lastOrNull() == Settings) backStack.add(CurrencySettings) },
                )
            }
            entry<CurrencySettings>(metadata = dialogMetadata) {
                CurrencySettingsDialog(
                    model = viewModel { SettingsViewModels.currency() },
                    onClose = { close(CurrencySettings) },
                )
            }
        },
    )
}
