package com.cotapass.feature.receipts.data

import com.cotapass.core.database.ReceiptCategory
import com.cotapass.core.database.ReceiptEntity
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification

internal fun ReceiptEntity.toDomain(): Receipt = Receipt(
    id = id,
    tripId = tripId,
    merchantName = merchantName,
    originalAmountMinor = originalAmountMinor,
    originalCurrencyCode = originalCurrencyCode,
    convertedAmountUsdCents = convertedAmountUsdCents,
    classification = when (category) {
        ReceiptCategory.QUOTA -> ReceiptClassification.QUOTA
        ReceiptCategory.PERSONAL_USE_EXEMPT -> ReceiptClassification.PERSONAL_USE_EXEMPT
    },
    purchasedOnEpochDay = purchasedOnEpochDay,
    imagePath = imagePath,
)

internal fun Receipt.toEntity(): ReceiptEntity = ReceiptEntity(
    id = id,
    tripId = tripId,
    merchantName = merchantName,
    originalAmountMinor = originalAmountMinor,
    originalCurrencyCode = originalCurrencyCode,
    convertedAmountUsdCents = convertedAmountUsdCents,
    category = classification.toCategory(),
    purchasedOnEpochDay = purchasedOnEpochDay,
    imagePath = imagePath,
)

internal fun ReceiptClassification.toCategory(): ReceiptCategory = when (this) {
    ReceiptClassification.QUOTA -> ReceiptCategory.QUOTA
    ReceiptClassification.PERSONAL_USE_EXEMPT -> ReceiptCategory.PERSONAL_USE_EXEMPT
}
