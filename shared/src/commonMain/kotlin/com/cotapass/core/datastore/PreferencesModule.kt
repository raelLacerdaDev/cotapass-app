package com.cotapass.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import okio.Path
import org.koin.dsl.module

internal const val preferencesFileName = "cotapass.preferences_pb"

internal class PreferencesPath(val value: Path)

internal val preferencesModule = module {
    single {
        val path = get<PreferencesPath>().value
        PreferenceDataStoreFactory.createWithPath { path }
    }
}
