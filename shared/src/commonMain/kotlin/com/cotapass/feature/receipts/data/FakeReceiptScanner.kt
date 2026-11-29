package com.cotapass.feature.receipts.data

import com.cotapass.feature.receipts.domain.ReceiptCurrency
import com.cotapass.feature.receipts.domain.ReceiptScanner
import com.cotapass.feature.receipts.domain.ReceiptSuggestion

internal class FakeReceiptScanner : ReceiptScanner {
    override suspend fun scan(image: ByteArray, currency: ReceiptCurrency): ReceiptSuggestion {
        require(image.isNotEmpty())
        val amount = if (currency.fractionDigits == 0) "2500" else "24,90"
        return ReceiptSuggestion("Loja de demonstração", amount)
    }
}
