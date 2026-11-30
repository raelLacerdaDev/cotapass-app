package com.raellacerda.developer.cotapass.receipts

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cotapass.feature.receipts.ui.NewReceiptFilterEffect
import com.cotapass.feature.receipts.ui.NewReceiptFilterEvent
import com.cotapass.feature.receipts.ui.ReceiptViewModels
import com.raellacerda.developer.cotapass.trips.NightSkySheet
import com.raellacerda.developer.cotapass.trips.TripNotice

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NewReceiptFilterDialog(onClose: () -> Unit, onSaved: (String) -> Unit) {
    val owner = remember {
        object : ViewModelStoreOwner {
            override val viewModelStore = ViewModelStore()
        }
    }
    DisposableEffect(owner) {
        onDispose { owner.viewModelStore.clear() }
    }
    val model = viewModel(viewModelStoreOwner = owner) { ReceiptViewModels.filter() }
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(model) {
        model.effects.collect { effect ->
            when (effect) {
                is NewReceiptFilterEffect.Saved -> onSaved(effect.id)
            }
        }
    }

    NightSkySheet("Novo filtro personalizado", "Cancelar", onClose, state.isSaving) {
        Text("Informe uma palavra-chave, um valor mínimo ou ambos.")
        OutlinedTextField(
            value = state.name,
            onValueChange = { model.onEvent(NewReceiptFilterEvent.NameChanged(it)) },
            label = { Text("Nome do filtro") },
            singleLine = true,
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.keyword,
            onValueChange = { model.onEvent(NewReceiptFilterEvent.KeywordChanged(it)) },
            label = { Text("Palavra-chave") },
            singleLine = true,
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.minimumUsd,
            onValueChange = { model.onEvent(NewReceiptFilterEvent.MinimumChanged(it)) },
            label = { Text("Valor mínimo (USD)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            enabled = !state.isSaving,
            modifier = Modifier.fillMaxWidth(),
        )
        state.error?.let { TripNotice(it, isError = true) }
        Button(modifier = Modifier.fillMaxWidth(), onClick = { model.onEvent(NewReceiptFilterEvent.Save) }, enabled = !state.isSaving) {
            Text(if (state.isSaving) "Salvando…" else "Salvar filtro")
        }
    }
}
