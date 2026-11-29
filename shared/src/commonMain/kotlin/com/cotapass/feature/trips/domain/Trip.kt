package com.cotapass.feature.trips.domain

import kotlin.uuid.Uuid

private val currencyCodePattern = Regex("[A-Z]{3}")

internal enum class TravelMode {
    AIR,
    LAND,
}

internal data class Trip(
    val title: String,
    val destination: String,
    val travelMode: TravelMode,
    val startsOnEpochDay: Long,
    val endsOnEpochDay: Long?,
    val baseCurrencyCode: String,
    val id: String = Uuid.random().toString(),
) {
    fun validateForWrite() {
        require(id.isNotBlank()) { "O identificador da viagem é obrigatório." }
        require(title.isNotBlank()) { "O título da viagem é obrigatório." }
        require(destination.isNotBlank()) { "O destino da viagem é obrigatório." }
        require(endsOnEpochDay == null || endsOnEpochDay >= startsOnEpochDay) {
            "O fim da viagem deve ocorrer no dia do início ou depois."
        }
        require(currencyCodePattern.matches(baseCurrencyCode)) {
            "A moeda base deve ter três letras maiúsculas, como USD."
        }
    }
}
