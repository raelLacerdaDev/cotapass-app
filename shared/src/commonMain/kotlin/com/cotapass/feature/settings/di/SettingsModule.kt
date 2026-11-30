package com.cotapass.feature.settings.di

import com.cotapass.feature.settings.data.DataStoreOfficialPtaxRepository
import com.cotapass.feature.settings.data.DataStoreSettingsRepository
import com.cotapass.feature.settings.data.PtaxApi
import com.cotapass.feature.settings.data.PtaxClosingSource
import com.cotapass.feature.settings.domain.OfficialPtaxRepository
import com.cotapass.feature.settings.domain.SettingsRepository
import com.cotapass.feature.settings.ui.CurrencySettingsViewModel
import com.cotapass.feature.settings.ui.SettingsViewModel
import org.koin.dsl.module

internal val settingsModule = module {
    single<SettingsRepository> { DataStoreSettingsRepository(get()) }
    single<PtaxClosingSource> { PtaxApi(get()) }
    single<OfficialPtaxRepository> { DataStoreOfficialPtaxRepository(get(), get()) }
    factory { SettingsViewModel(get(), get()) }
    factory { CurrencySettingsViewModel(get()) }
}
