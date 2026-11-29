package com.cotapass.feature.settings.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

class IosSettingsScope {
    private val store = ViewModelStore()
    private val provider = ViewModelProvider.create(
        store = store,
        factory = viewModelFactory {
            initializer { SettingsViewModels.settings() }
            initializer { SettingsViewModels.currency() }
        },
    )

    fun settings(): SettingsViewModel = provider[SettingsViewModel::class]

    fun currency(): CurrencySettingsViewModel = provider[CurrencySettingsViewModel::class]

    fun close() {
        store.clear()
    }
}
