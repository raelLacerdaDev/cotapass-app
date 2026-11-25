package com.cotapass.core.database

import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

internal actual class AppDatabaseBuilderProvider {
    @OptIn(ExperimentalForeignApi::class)
    actual fun create(): RoomDatabase.Builder<AppDatabase> {
        val documents = NSFileManager.defaultManager.URLForDirectory(
            directory = NSDocumentDirectory,
            inDomain = NSUserDomainMask,
            appropriateForURL = null,
            create = true,
            error = null,
        )
        val directoryPath = checkNotNull(documents?.path) {
            "Não foi possível obter o caminho do diretório Documents para o banco de dados."
        }
        return Room.databaseBuilder<AppDatabase>(name = "$directoryPath/$DATABASE_FILE_NAME")
    }
}
