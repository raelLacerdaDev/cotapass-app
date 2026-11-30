package com.cotapass.feature.receipts.ui

import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.settings.domain.AppPreferences
import com.cotapass.feature.settings.domain.DisplayCurrency
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.domain.calculateTripQuota
import com.cotapass.feature.trips.domain.convertUsdCents

data class QuotaAmount(val label: String, val usd: String, val converted: String?)

data class QuotaSummary(
    val amounts: List<QuotaAmount>,
    val progress: Double,
    val alert: String?,
    val exchangeNote: String?,
    val referenceDay: Long?,
    val exchangeUpdatedAt: String? = null,
)

internal fun buildQuotaSummary(mode: TravelMode, receipts: List<Receipt>, preferences: AppPreferences): QuotaSummary {
    val quota = calculateTripQuota(mode, receipts)
    val currency = preferences.displayCurrency
    val rate = when (currency) {
        DisplayCurrency.BRL -> preferences.brlRate
        DisplayCurrency.EUR -> preferences.eurPerUsdTimesTenThousand
        DisplayCurrency.USD -> null
    }
    val rows = listOf(
        "Cota da viagem" to quota.limit,
        "Compras registradas" to quota.total,
        "Entra na cota" to quota.subjectToQuota,
        "Uso pessoal" to quota.personalUse,
        "Cota disponível" to quota.available,
        "Excedente" to quota.excess,
        "Imposto estimado" to quota.estimatedTax,
    )
    var conversionOverflow = false
    val amounts = rows.map { (label, cents) ->
        val converted = rate?.let {
            try {
                val symbol = if (currency == DisplayCurrency.BRL) "R$" else "€"
                formatMoney(symbol, convertUsdCents(cents, it), 2)
            } catch (_: IllegalArgumentException) {
                conversionOverflow = true
                null
            }
        }
        QuotaAmount(label, formatMoney("US$", cents, 2), converted)
    }
    val note = when {
        conversionOverflow -> "Alguns valores em ${currency.code} excedem a capacidade de exibição."
        currency == DisplayCurrency.USD -> null
        rate == null && currency == DisplayCurrency.BRL -> "Consulte a PTAX em Ajustes ou cadastre uma cotação manual."
        rate == null -> "Cadastre a taxa de EUR por USD em Moeda e PTAX para ver o equivalente."
        currency == DisplayCurrency.BRL && preferences.officialPtax != null -> "Conversão pela PTAX do BCB · Venda no fechamento"
        currency == DisplayCurrency.BRL -> "Conversão com cotação manual USD/BRL"
        else -> "Conversão com taxa manual EUR por USD."
    }
    val alert = when {
        !preferences.quotaAlertEnabled || !quota.reachedAlert -> null
        quota.excess > 0 -> "Você ultrapassou a cota da viagem."
        quota.available == 0L -> "Você atingiu a cota da viagem."
        else -> "Você já usou pelo menos 80% da cota."
    }
    return QuotaSummary(
        amounts = amounts,
        progress = (quota.subjectToQuota.toDouble() / quota.limit).coerceIn(0.0, 1.0),
        alert = alert,
        exchangeNote = note,
        referenceDay = preferences.brlReferenceDay?.takeIf { currency == DisplayCurrency.BRL },
        exchangeUpdatedAt = preferences.officialPtax?.updatedAtText?.takeIf { currency == DisplayCurrency.BRL },
    )
}

internal fun formatMoney(symbol: String, minor: Long, fractionDigits: Int): String {
    val digits = minor.toString().removePrefix("-").padStart(fractionDigits + 1, '0')
    val whole = digits.dropLast(fractionDigits).reversed().chunked(3).joinToString(".").reversed()
    val fraction = if (fractionDigits == 0) "" else ",${digits.takeLast(fractionDigits)}"
    val sign = if (minor < 0) "-" else ""
    return "$symbol $sign$whole$fraction"
}
