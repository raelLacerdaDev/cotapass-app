package com.cotapass.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase

internal actual class AppDatabaseBuilderProvider(context: Context) {
    private val appContext = context.applicationContext

    actual fun create(): RoomDatabase.Builder<AppDatabase> =
        Room.databaseBuilder<AppDatabase>(
            context = appContext,
            name = appContext.getDatabasePath(DATABASE_FILE_NAME).absolutePath,
        )
}
