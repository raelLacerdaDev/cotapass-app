package com.cotapass.feature.receipts.domain

import kotlin.uuid.Uuid

enum class ReceiptClassification(val label: String) {
    QUOTA("Entra na cota"),
    PERSONAL_USE_EXEMPT("Uso pessoal isento"),
}

enum class ReceiptCurrency(val fractionDigits: Int) {
    USD(2), EUR(2), GBP(2), JPY(0), BRL(2);

    val code: String get() = name
}

internal data class Receipt(
    val tripId: String,
    val merchantName: String,
    val originalAmountMinor: Long,
    val originalCurrencyCode: String,
    val convertedAmountUsdCents: Long,
    val classification: ReceiptClassification,
    val purchasedOnEpochDay: Long,
    val imagePath: String? = null,
    val id: String = Uuid.random().toString(),
) {
    fun validateForWrite() {
        require(id.isNotBlank() && tripId.isNotBlank()) { "A nota precisa estar vinculada a uma viagem." }
        require(merchantName.isNotBlank()) { "Informe o estabelecimento." }
        require(originalAmountMinor > 0) { "Informe um valor original positivo." }
        require(convertedAmountUsdCents > 0) { "Informe um valor positivo em dólares." }
        require(ReceiptCurrency.entries.any { it.code == originalCurrencyCode }) { "Selecione a moeda da compra." }
        require(originalCurrencyCode != "USD" || originalAmountMinor == convertedAmountUsdCents) {
            "Compras em USD usam o valor original como equivalente em dólares."
        }
    }
}
