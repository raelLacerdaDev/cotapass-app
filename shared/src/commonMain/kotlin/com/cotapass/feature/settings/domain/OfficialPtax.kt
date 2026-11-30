package com.cotapass.feature.settings.domain

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal val firstBrlDay = LocalDate(1994, 7, 1)
internal val brasiliaTimeZone = TimeZone.of("America/Sao_Paulo")

data class OfficialPtaxQuote(
    val brlPerUsdTimesTenThousand: Long,
    val referenceEpochDay: Long,
    val updatedAtEpochMillis: Long,
) {
    init {
        require(brlPerUsdTimesTenThousand > 0)
    }

    val rateText: String
        get() = brlPerUsdTimesTenThousand.formatExchangeRate()

    val updatedAtText: String
        get() {
            val time = Instant.fromEpochMilliseconds(updatedAtEpochMillis).toLocalDateTime(brasiliaTimeZone)
            val (year, month, day) = time.date.toString().split('-')
            val hour = time.hour.toString().padStart(2, '0')
            val minute = time.minute.toString().padStart(2, '0')
            return "$day/$month/$year às $hour:$minute (Brasília)"
        }
}

internal fun interface OfficialPtaxRepository {
    suspend fun refresh(requestedEpochDay: Long): OfficialPtaxQuote?
}
