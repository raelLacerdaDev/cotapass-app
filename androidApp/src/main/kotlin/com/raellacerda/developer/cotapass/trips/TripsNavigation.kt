package com.raellacerda.developer.cotapass.trips

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.scene.DialogSceneStrategy
import androidx.navigation3.ui.NavDisplay
import com.cotapass.feature.trips.ui.TripsViewModels
import kotlinx.serialization.Serializable

@Serializable
private data object TripsHome : NavKey

@Serializable
private data object NewTrip : NavKey

@Serializable
private data class SelectedTrip(val id: String) : NavKey

@Composable
internal fun TripsNavigation() {
    val backStack = rememberNavBackStack(TripsHome)
    val dialogStrategy = remember { DialogSceneStrategy<NavKey>() }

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
                    onCreate = { if (backStack.lastOrNull() == TripsHome) backStack.add(NewTrip) },
                    onSelect = { id ->
                        if (backStack.lastOrNull() == TripsHome) backStack.add(SelectedTrip(id))
                    },
                )
            }
            entry<NewTrip>(
                metadata = DialogSceneStrategy.dialog(
                    DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                ),
            ) {
                NewTripDialog(
                    model = viewModel { TripsViewModels.form() },
                    onCancel = { if (backStack.lastOrNull() == NewTrip) backStack.removeAt(backStack.lastIndex) },
                    onSaved = { id ->
                        if (backStack.lastOrNull() == NewTrip) {
                            backStack[backStack.lastIndex] = SelectedTrip(id)
                        }
                    },
                )
            }
            entry<SelectedTrip> { route ->
                SelectedTripScreen(
                    id = route.id,
                    model = viewModel { TripsViewModels.list() },
                    onBack = { if (backStack.lastOrNull() == route) backStack.removeAt(backStack.lastIndex) },
                )
            }
        },
    )
}
