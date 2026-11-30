package com.cotapass.core.di

import com.cotapass.core.database.AppDatabaseBuilderProvider
import com.cotapass.core.datastore.PreferencesPath
import com.cotapass.core.datastore.preferencesFileName
import kotlinx.cinterop.ExperimentalForeignApi
import com.cotapass.core.platform.ReceiptPhotoDirectory
import com.cotapass.core.platform.ReceiptPhotoStorage
import com.cotapass.feature.receipts.data.VisionReceiptScanner
import com.cotapass.feature.receipts.domain.ReceiptScanner
import com.cotapass.feature.settings.data.ptaxHttpClient
import io.ktor.client.engine.darwin.Darwin
import okio.Path.Companion.toPath
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

object IosBootstrap {
    fun start() {
        initKoin()
    }
}

@OptIn(ExperimentalForeignApi::class)
internal actual fun platformModule(): Module = module {
    single { ptaxHttpClient(Darwin) }
    single<ReceiptScanner> { VisionReceiptScanner() }
    single {
        val directory = ReceiptPhotoDirectory()
        ReceiptPhotoStorage(directory::path)
    }
    single { AppDatabaseBuilderProvider() }
    single {
        val directory = checkNotNull(
            NSFileManager.defaultManager.URLForDirectory(
                directory = NSApplicationSupportDirectory,
                inDomain = NSUserDomainMask,
                appropriateForURL = null,
                create = true,
                error = null,
            )?.path,
        ) { "Não foi possível acessar o diretório Application Support." }
        PreferencesPath(directory.toPath() / preferencesFileName)
    }
}
