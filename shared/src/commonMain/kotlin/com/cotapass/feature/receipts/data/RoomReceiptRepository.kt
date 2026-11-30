package com.cotapass.feature.receipts.data

import com.cotapass.core.database.ReceiptDao
import com.cotapass.core.platform.ReceiptPhotoStorage
import com.cotapass.core.platform.ReceiptPhotos
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.domain.ReceiptRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

internal class RoomReceiptRepository(
    private val dao: ReceiptDao,
    private val storage: ReceiptPhotoStorage,
    private val photos: ReceiptPhotos,
) : ReceiptRepository {
    override fun observeByTrip(tripId: String): Flow<List<Receipt>> = flow {
        photos.collectOrphans()
        emitAll(dao.observeByTripId(tripId).map { entities -> entities.map { it.toDomain() } })
    }

    override suspend fun insert(receipt: Receipt, photo: ByteArray) {
        receipt.validateForWrite()
        photos.mutate {
            val key = storage.write(photo)
            dao.insert(receipt.copy(imagePath = key).toEntity())
        }
    }

    override suspend fun reclassify(tripId: String, id: String, classification: ReceiptClassification): Boolean =
        dao.updateCategory(tripId, id, classification.toCategory()) > 0

    override suspend fun delete(tripId: String, id: String): Boolean =
        photos.mutate { dao.deleteByTripAndId(tripId, id) > 0 }

    override suspend fun readPhoto(tripId: String, id: String): ByteArray? =
        dao.findByTripAndId(tripId, id)?.imagePath?.let { storage.read(it) }
}
