package com.raellacerda.developer.cotapass.receipts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.cotapass.feature.receipts.ui.NewReceiptFilterEffect
import com.cotapass.feature.receipts.ui.NewReceiptFilterEvent
import com.cotapass.feature.receipts.ui.ReceiptViewModels
import com.raellacerda.developer.cotapass.trips.TripNotice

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

    AlertDialog(
        onDismissRequest = onClose,
        properties = DialogProperties(dismissOnBackPress = !state.isSaving, dismissOnClickOutside = !state.isSaving),
        title = { Text("Novo filtro personalizado") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
            }
        },
        confirmButton = {
            Button(onClick = { model.onEvent(NewReceiptFilterEvent.Save) }, enabled = !state.isSaving) {
                Text(if (state.isSaving) "Salvando…" else "Salvar filtro")
            }
        },
        dismissButton = { TextButton(onClick = onClose, enabled = !state.isSaving) { Text("Cancelar") } },
    )
}
