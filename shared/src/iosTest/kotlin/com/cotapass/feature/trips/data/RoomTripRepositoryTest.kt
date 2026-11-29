package com.cotapass.feature.trips.data

import androidx.room.Room
import com.cotapass.core.database.AppDatabase
import com.cotapass.core.database.getRoomDatabase
import com.cotapass.core.platform.ReceiptPhotoStorage
import com.cotapass.core.platform.ReceiptPhotos
import com.cotapass.feature.trips.di.tripsModule
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.domain.Trip
import com.cotapass.feature.trips.domain.TripRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okio.FileSystem
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

class RoomTripRepositoryTest {
    @Test
    fun crudEmitsChangesFromRoomThroughKoinRepository() = runBlocking {
        val database = getRoomDatabase(Room.inMemoryDatabaseBuilder<AppDatabase>())
        try {
            val koinApp = koinApplication {
                modules(tripsModule, module {
                    single { database.tripDao() }
                    single { receiptPhotos(database) }
                })
            }
            try {
                val repository = koinApp.koin.get<TripRepository>()
                withTimeout(15_000) {
                    val emissions = Channel<List<Trip>>()
                    val collector = launch {
                        repository.observeAll().collect { emissions.send(it) }
                    }
                    try {
                        assertEquals(emptyList(), emissions.receive())

                        val created = sampleTrip()
                        assertEquals(created.id, Uuid.parse(created.id).toString())
                        assertNotEquals(created.id, sampleTrip().id)
                        repository.insert(created)
                        assertEquals(listOf(created), emissions.receive())

                        val updated = created.copy(
                            title = "Viagem de férias",
                            travelMode = TravelMode.LAND,
                            endsOnEpochDay = created.startsOnEpochDay,
                            baseCurrencyCode = "BRL",
                        )
                        assertEquals(created.id, updated.id)
                        assertTrue(repository.update(updated))
                        assertEquals(listOf(updated), emissions.receive())

                        assertTrue(repository.delete(updated.id))
                        assertEquals(emptyList(), emissions.receive())
                        assertFalse(repository.update(updated))
                        assertFalse(repository.delete(updated.id))
                    } finally {
                        collector.cancel()
                    }
                }
            } finally {
                koinApp.close()
            }
        } finally {
            database.close()
        }
    }

    @Test
    fun validatesWritesAndPreservesRowsCreatedBeforeTheRepository() = runBlocking {
        val database = getRoomDatabase(Room.inMemoryDatabaseBuilder<AppDatabase>())
        try {
            withTimeout(15_000) {
                val tripDao = database.tripDao()
                val repository = RoomTripRepository(tripDao, receiptPhotos(database))
                val trip = sampleTrip()
                val invalidTrips = listOf(
                    trip.copy(id = ""),
                    trip.copy(title = "   "),
                    trip.copy(destination = ""),
                    trip.copy(endsOnEpochDay = trip.startsOnEpochDay - 1),
                    trip.copy(baseCurrencyCode = "usd"),
                )
                for (invalid in invalidTrips) {
                    assertFailsWith<IllegalArgumentException> { repository.insert(invalid) }
                }
                assertTrue(repository.observeAll().first().isEmpty())

                val legacy = trip.copy(id = "legacy-id", baseCurrencyCode = "usd")
                tripDao.insert(legacy.toEntity())
                assertEquals(listOf(legacy), repository.observeAll().first())
                assertFailsWith<IllegalArgumentException> { repository.update(legacy) }
                assertEquals(listOf(legacy), repository.observeAll().first())
                assertTrue(repository.update(legacy.copy(baseCurrencyCode = "USD")))
            }
        } finally {
            database.close()
        }
    }

    private fun receiptPhotos(database: AppDatabase): ReceiptPhotos {
        val location = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / Uuid.random().toString()
        return ReceiptPhotos(database.receiptDao(), ReceiptPhotoStorage { location })
    }

    private fun sampleTrip(): Trip = Trip(
        title = "Férias",
        destination = "Assunção",
        travelMode = TravelMode.AIR,
        startsOnEpochDay = 20_000,
        endsOnEpochDay = null,
        baseCurrencyCode = "USD",
    )
}
