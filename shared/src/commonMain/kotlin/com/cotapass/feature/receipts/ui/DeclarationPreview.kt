package com.cotapass.feature.receipts.ui

import com.cotapass.feature.trips.ui.TripListItem
import kotlin.time.Instant

data class DeclarationPreview(val text: String, val destination: String = "", val totals: List<QuotaAmount> = emptyList())

internal fun TripReceiptsState.buildDeclaration(trip: TripListItem): DeclarationPreview? {
    val summary = quota ?: return null
    if (isLoading || loadError != null) return null
    val text = buildString {
        appendLine("CotaPass | Extrato de apoio à e-DBV")
        appendLine("Resumo informativo. A declaração oficial é preenchida e transmitida no sistema da Receita Federal.")
        appendLine()
        appendLine("Viagem: ${trip.title.singleLine()}")
        appendLine("Destino: ${trip.destination.singleLine()}")
        appendLine("Entrada no Brasil: ${trip.entryMode.label}")
        val start = trip.startsOnEpochDay.isoDate()
        val end = trip.endsOnEpochDay?.isoDate()
        appendLine("Período: ${if (end == null) start else "$start a $end"}")
        appendLine()
        appendLine("Resumo em USD")
        summary.amounts.forEach { appendLine("${it.label}: ${it.usd}") }
        appendLine()
        appendLine("Notas (${receipts.size})")
        if (receipts.isEmpty()) appendLine("Nenhuma nota cadastrada.")
        receipts.forEach { receipt ->
            appendLine("- ${receipt.purchaseDay.isoDate()} | ${receipt.merchant.singleLine()} | ${receipt.amountLabel} | ${receipt.usdLabel} | ${receipt.classificationLabel}")
        }
    }
    return DeclarationPreview(text, trip.destination, summary.amounts.filter {
        it.metric == QuotaMetric.USED || it.metric == QuotaMetric.PERSONAL || it.metric == QuotaMetric.TAX
    })
}

private fun String.singleLine(): String = lineSequence().joinToString(" ") { it.trim() }
private fun Long.isoDate(): String = Instant.fromEpochSeconds(this * 86_400).toString().substringBefore('T')
