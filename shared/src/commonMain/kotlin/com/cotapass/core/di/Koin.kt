package com.cotapass.core.di

import com.cotapass.feature.receipts.di.receiptsModule
import com.cotapass.feature.settings.di.settingsModule
import com.cotapass.feature.trips.di.tripsModule
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module

internal expect fun platformModule(): Module

internal fun initKoin(configure: KoinApplication.() -> Unit = {}) {
    startKoin {
        configure()
        modules(platformModule(), coreModule, tripsModule, settingsModule, receiptsModule)
    }
}
