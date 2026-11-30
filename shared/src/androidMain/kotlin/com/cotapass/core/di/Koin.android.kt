package com.cotapass.core.di

import android.content.Context
import com.cotapass.core.database.AppDatabaseBuilderProvider
import com.cotapass.core.datastore.PreferencesPath
import com.cotapass.core.datastore.preferencesFileName
import com.cotapass.core.platform.ReceiptPhotoDirectory
import com.cotapass.core.platform.ReceiptPhotoStorage
import com.cotapass.feature.receipts.data.MlKitReceiptScanner
import com.cotapass.feature.receipts.domain.ReceiptScanner
import com.cotapass.feature.settings.data.ptaxHttpClient
import io.ktor.client.engine.okhttp.OkHttp
import okio.Path.Companion.toPath
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.Module
import org.koin.dsl.module

fun initKoinAndroid(context: Context) {
    initKoin { androidContext(context.applicationContext) }
}

internal actual fun platformModule(): Module = module {
    single { ptaxHttpClient(OkHttp) }
    single<ReceiptScanner> { MlKitReceiptScanner() }
    single {
        val directory = ReceiptPhotoDirectory(androidContext())
        ReceiptPhotoStorage(directory::path)
    }
    single { AppDatabaseBuilderProvider(androidContext()) }
    single {
        val file = androidContext().filesDir.resolve(preferencesFileName)
        PreferencesPath(file.absolutePath.toPath())
    }
}
