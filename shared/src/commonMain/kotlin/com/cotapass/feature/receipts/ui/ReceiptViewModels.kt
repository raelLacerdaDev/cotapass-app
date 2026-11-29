package com.cotapass.feature.receipts.ui

import com.cotapass.feature.trips.ui.TripEntryMode
import org.koin.core.parameter.parametersOf
import org.koin.mp.KoinPlatform

object ReceiptViewModels {
    fun scanner(tripId: String, currency: String, todayEpochDay: Long): ReceiptScannerViewModel =
        KoinPlatform.getKoin().get { parametersOf(tripId, currency, todayEpochDay) }

    fun list(tripId: String, mode: TripEntryMode): TripReceiptsViewModel =
        KoinPlatform.getKoin().get { parametersOf(tripId, mode) }

    fun filter(): NewReceiptFilterViewModel = KoinPlatform.getKoin().get()
}
