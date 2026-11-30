package com.cotapass.feature.trips.ui

enum class TripCover(val assetName: String) {
    ORLANDO("trip_orlando"),
    EUROPE("trip_europe"),
    PARAGUAY("trip_paraguay"),
}

internal val TripListItem.cover: TripCover?
    get() {
        val place = destination.lowercase()
        return when {
            listOf("orlando", "flórida", "florida").any(place::contains) -> TripCover.ORLANDO
            listOf("lisboa", "lisbon", "paris").any(place::contains) -> TripCover.EUROPE
            listOf("ciudad del este", "paraguai", "paraguay", "assunção", "assuncao", "asunción", "asuncion")
                .any(place::contains) -> TripCover.PARAGUAY
            else -> null
        }
    }
