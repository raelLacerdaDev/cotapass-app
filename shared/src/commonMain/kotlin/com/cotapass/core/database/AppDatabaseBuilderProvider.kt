package com.cotapass.core.database

import androidx.room.RoomDatabase

internal const val DATABASE_FILE_NAME = "cotapass.db"

internal expect class AppDatabaseBuilderProvider {
    fun create(): RoomDatabase.Builder<AppDatabase>
}
