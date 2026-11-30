package com.cotapass.feature.receipts

import androidx.room.Room
import com.cotapass.core.database.AppDatabase
import com.cotapass.core.database.ReceiptCategory
import com.cotapass.core.database.getRoomDatabase
import com.cotapass.core.platform.ReceiptPhotoStorage
import com.cotapass.core.platform.ReceiptPhotos
import com.cotapass.feature.receipts.data.RoomReceiptRepository
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.trips.data.RoomTripRepository
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.domain.Trip
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okio.FileSystem
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

class ReceiptRepositoryTest {
    @Test
    fun savesReadsDeletesAndCompensatesFailedRoomInsert() = runBlocking {
        withTimeout(15_000) {
            val database = getRoomDatabase(Room.inMemoryDatabaseBuilder<AppDatabase>())
            val folder = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / Uuid.random().toString()
            val storage = ReceiptPhotoStorage { folder }
            val photos = ReceiptPhotos(database.receiptDao(), storage)
            val trips = RoomTripRepository(database.tripDao(), photos)
            val receipts = RoomReceiptRepository(database.receiptDao(), storage, photos)
            try {
                val trip = fixtureTrip()
                trips.insert(trip)
                val receipt = fixtureReceipt(trip.id)
                val bytes = byteArrayOf(1, 2, 3)

                receipts.insert(receipt, bytes)
                val saved = receipts.observeByTrip(trip.id).first().single()
                assertEquals(receipt, saved.copy(imagePath = null))
                val photoKey = assertNotNull(saved.imagePath)
                assertContentEquals(bytes, receipts.readPhoto(trip.id, receipt.id))
                assertNull(receipts.readPhoto("another-trip", receipt.id))
                assertFalse(receipts.delete("another-trip", receipt.id))
                assertFalse(receipts.reclassify("another-trip", receipt.id, ReceiptClassification.PERSONAL_USE_EXEMPT))
                val quotaTotals = database.receiptDao().observeQuotaTotals(ReceiptCategory.QUOTA)
                assertEquals(receipt.convertedAmountUsdCents.toDouble(), quotaTotals.first().single().cents)
                assertTrue(receipts.reclassify(trip.id, receipt.id, ReceiptClassification.PERSONAL_USE_EXEMPT))
                assertTrue(quotaTotals.first().isEmpty())
                val reclassified = receipts.observeByTrip(trip.id).first().single()
                assertEquals(saved.copy(classification = ReceiptClassification.PERSONAL_USE_EXEMPT), reclassified)

                assertFails { receipts.insert(receipt.copy(tripId = "missing", id = "other"), byteArrayOf(4)) }
                assertFails { receipts.insert(receipt, byteArrayOf(5)) }
                assertEquals(listOf(photoKey), FileSystem.SYSTEM.list(folder).map { it.name })
                assertContentEquals(bytes, receipts.readPhoto(trip.id, receipt.id))

                assertTrue(receipts.delete(trip.id, receipt.id))
                assertTrue(receipts.observeByTrip(trip.id).first().isEmpty())
                assertTrue(FileSystem.SYSTEM.list(folder).isEmpty())
            } finally {
                database.close()
                FileSystem.SYSTEM.deleteRecursively(folder, mustExist = false)
            }
        }
    }

    @Test
    fun recoversAbandonedFilesAndCleansPhotosAfterTripCascade() = runBlocking {
        withTimeout(15_000) {
            val database = getRoomDatabase(Room.inMemoryDatabaseBuilder<AppDatabase>())
            val folder = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / Uuid.random().toString()
            val storage = ReceiptPhotoStorage { folder }
            val photos = ReceiptPhotos(database.receiptDao(), storage)
            val trips = RoomTripRepository(database.tripDao(), photos)
            val receipts = RoomReceiptRepository(database.receiptDao(), storage, photos)
            try {
                val trip = fixtureTrip()
                trips.insert(trip)
                receipts.insert(fixtureReceipt(trip.id), byteArrayOf(1))
                val orphan = storage.write(byteArrayOf(2))
                val pending = folder / "${Uuid.random()}.pending"
                val foreign = folder / "unmanaged.txt"
                FileSystem.SYSTEM.write(pending) { writeUtf8("incomplete") }
                FileSystem.SYSTEM.write(foreign) { writeUtf8("outside managed file names") }

                trips.observeAll().first()
                assertFalse(FileSystem.SYSTEM.exists(folder / orphan))
                assertFalse(FileSystem.SYSTEM.exists(pending))
                assertTrue(FileSystem.SYSTEM.exists(foreign))

                val saved = receipts.observeByTrip(trip.id).first().single()
                val key = assertNotNull(saved.imagePath)
                assertTrue(FileSystem.SYSTEM.exists(folder / key))
                assertTrue(trips.delete(trip.id))
                assertTrue(receipts.observeByTrip(trip.id).first().isEmpty())
                assertFalse(FileSystem.SYSTEM.exists(folder / key))
                assertTrue(FileSystem.SYSTEM.exists(foreign))
            } finally {
                database.close()
                FileSystem.SYSTEM.deleteRecursively(folder, mustExist = false)
            }
        }
    }

    private fun fixtureTrip() = Trip("Férias", "Assunção", TravelMode.LAND, 20_000, null, "USD")

    private fun fixtureReceipt(tripId: String) =
        Receipt(tripId, "Loja", 2_490, "USD", 2_490, ReceiptClassification.QUOTA, 20_000)
}
