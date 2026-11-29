package com.cotapass.feature.settings.ui

import org.koin.mp.KoinPlatform

object SettingsViewModels {
    fun settings(): SettingsViewModel = KoinPlatform.getKoin().get()

    fun currency(): CurrencySettingsViewModel = KoinPlatform.getKoin().get()
}
