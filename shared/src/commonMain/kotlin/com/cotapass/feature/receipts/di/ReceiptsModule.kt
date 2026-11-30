package com.cotapass.feature.receipts.di

import com.cotapass.feature.receipts.data.DataStoreReceiptFilters
import com.cotapass.feature.receipts.data.FakeReceiptScanner
import com.cotapass.feature.receipts.data.RoomReceiptRepository
import com.cotapass.feature.receipts.domain.ReceiptFiltersRepository
import com.cotapass.feature.receipts.domain.ReceiptRepository
import com.cotapass.feature.receipts.domain.ReceiptScanner
import com.cotapass.feature.receipts.ui.NewReceiptFilterViewModel
import com.cotapass.feature.receipts.ui.ReceiptDetailViewModel
import com.cotapass.feature.receipts.ui.ReceiptScannerViewModel
import com.cotapass.feature.receipts.ui.TripReceiptsViewModel
import com.cotapass.feature.trips.ui.TripEntryMode
import org.koin.dsl.module

internal val receiptsModule = module {
    single<ReceiptRepository> { RoomReceiptRepository(get(), get(), get()) }
    single<ReceiptFiltersRepository> { DataStoreReceiptFilters(get()) }
    factory { NewReceiptFilterViewModel(get()) }
    single<ReceiptScanner> { FakeReceiptScanner() }

    factory { (tripId: String, currency: String, today: Long) ->
        ReceiptScannerViewModel(tripId, currency, today, get(), get())
    }
    factory { (tripId: String, receiptId: String, mode: TripEntryMode) ->
        ReceiptDetailViewModel(tripId, receiptId, mode, get())
    }
    factory { (tripId: String, mode: TripEntryMode) -> TripReceiptsViewModel(tripId, mode, get(), get(), get()) }
}
