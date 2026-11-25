package com.cotapass.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

internal enum class ReceiptCategory {
    QUOTA,
    PERSONAL_USE_EXEMPT,
}

@Entity(
    tableName = "receipts",
    foreignKeys = [
        ForeignKey(
            entity = TripEntity::class,
            parentColumns = ["id"],
            childColumns = ["tripId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["tripId", "purchasedOnEpochDay", "id"])],
)
internal data class ReceiptEntity(
    @PrimaryKey val id: String,
    val tripId: String,
    val merchantName: String,
    val originalAmountMinor: Long,
    val originalCurrencyCode: String,
    val convertedAmountUsdCents: Long,
    val category: ReceiptCategory,
    val purchasedOnEpochDay: Long,
    val imagePath: String?,
)
