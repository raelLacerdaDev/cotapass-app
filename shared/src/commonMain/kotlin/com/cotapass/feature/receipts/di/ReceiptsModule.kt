package com.cotapass.feature.receipts.di

import com.cotapass.feature.receipts.data.FakeReceiptScanner
import com.cotapass.feature.receipts.data.RoomReceiptRepository
import com.cotapass.feature.receipts.domain.ReceiptRepository
import com.cotapass.feature.receipts.domain.ReceiptScanner
import com.cotapass.feature.receipts.ui.ReceiptScannerViewModel
import com.cotapass.feature.receipts.ui.TripReceiptsViewModel
import org.koin.dsl.module

internal val receiptsModule = module {
    single<ReceiptRepository> { RoomReceiptRepository(get(), get(), get()) }
    single<ReceiptScanner> { FakeReceiptScanner() }

    factory { (tripId: String, currency: String, today: Long) ->
        ReceiptScannerViewModel(tripId, currency, today, get(), get())
    }
    factory { (tripId: String) -> TripReceiptsViewModel(tripId, get()) }
}
