package com.cotapass.feature.receipts.ui

import org.koin.core.parameter.parametersOf
import org.koin.mp.KoinPlatform

object ReceiptViewModels {
    fun scanner(tripId: String, currency: String, todayEpochDay: Long): ReceiptScannerViewModel =
        KoinPlatform.getKoin().get { parametersOf(tripId, currency, todayEpochDay) }

    fun list(tripId: String): TripReceiptsViewModel = KoinPlatform.getKoin().get { parametersOf(tripId) }
}
