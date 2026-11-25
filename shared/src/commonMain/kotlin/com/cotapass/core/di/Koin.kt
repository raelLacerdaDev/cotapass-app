package com.cotapass.core.di

import com.cotapass.core.datastore.preferencesModule
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module

internal expect fun platformModule(): Module

internal fun initKoin(configure: KoinApplication.() -> Unit = {}) {
    startKoin {
        configure()
        modules(platformModule(), preferencesModule)
    }
}
