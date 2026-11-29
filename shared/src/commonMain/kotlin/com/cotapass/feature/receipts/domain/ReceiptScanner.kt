package com.cotapass.feature.receipts.domain

internal data class ReceiptSuggestion(val merchantName: String, val originalAmountText: String)

internal fun interface ReceiptScanner {
    suspend fun scan(image: ByteArray, currency: ReceiptCurrency): ReceiptSuggestion
}
