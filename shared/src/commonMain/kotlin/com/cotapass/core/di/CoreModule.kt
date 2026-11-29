package com.cotapass.core.di

import com.cotapass.core.database.AppDatabase
import com.cotapass.core.database.AppDatabaseBuilderProvider
import com.cotapass.core.database.getRoomDatabase
import com.cotapass.core.datastore.preferencesModule
import com.cotapass.core.platform.ReceiptPhotos
import org.koin.dsl.module

internal val coreModule = module {
    includes(preferencesModule)
    single { getRoomDatabase(get<AppDatabaseBuilderProvider>().create()) }
    single { get<AppDatabase>().tripDao() }
    single { get<AppDatabase>().receiptDao() }
    single { ReceiptPhotos(get(), get()) }
}
