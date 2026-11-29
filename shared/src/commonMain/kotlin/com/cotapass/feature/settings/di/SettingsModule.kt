package com.cotapass.feature.settings.di

import com.cotapass.feature.settings.data.DataStoreSettingsRepository
import com.cotapass.feature.settings.domain.SettingsRepository
import com.cotapass.feature.settings.ui.CurrencySettingsViewModel
import com.cotapass.feature.settings.ui.SettingsViewModel
import org.koin.dsl.module

internal val settingsModule = module {
    single<SettingsRepository> { DataStoreSettingsRepository(get()) }
    factory { SettingsViewModel(get()) }
    factory { CurrencySettingsViewModel(get()) }
}
