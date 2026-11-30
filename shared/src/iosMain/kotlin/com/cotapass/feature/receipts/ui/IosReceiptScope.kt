package com.cotapass.feature.receipts.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.cotapass.core.platform.MAX_RECEIPT_PHOTO_BYTES
import com.cotapass.feature.trips.ui.TripEntryMode
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create
import platform.posix.memcpy

class IosReceiptScope(tripId: String, currency: String, todayEpochDay: Long, mode: TripEntryMode) {
    private val store = ViewModelStore()
    private val provider = ViewModelProvider.create(
        store = store,
        factory = viewModelFactory {
            initializer { ReceiptViewModels.list(tripId, mode) }
            initializer { ReceiptViewModels.filter() }
            initializer { ReceiptViewModels.scanner(tripId, currency, todayEpochDay) }
        },
    )

    fun list(): TripReceiptsViewModel = provider[TripReceiptsViewModel::class]

    fun filter(): NewReceiptFilterViewModel = provider[NewReceiptFilterViewModel::class]

    fun scanner(): ReceiptScannerViewModel = provider[ReceiptScannerViewModel::class]

    fun close() {
        store.clear()
    }
}

class IosReceiptDetailScope(tripId: String, receiptId: String, mode: TripEntryMode) {
    private val store = ViewModelStore()
    private val provider = ViewModelProvider.create(
        store = store,
        factory = viewModelFactory {
            initializer { ReceiptViewModels.detail(tripId, receiptId, mode) }
        },
    )

    fun detail(): ReceiptDetailViewModel = provider[ReceiptDetailViewModel::class]

    fun close() { store.clear() }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
object IosReceiptPhotos {
    fun select(model: ReceiptScannerViewModel, data: NSData) {
        if (data.length == 0uL || data.length > MAX_RECEIPT_PHOTO_BYTES.toULong()) {
            model.onEvent(ReceiptScannerEvent.ImportFailed)
            return
        }
        val bytes = ByteArray(data.length.toInt())
        bytes.usePinned { memcpy(it.addressOf(0), data.bytes, data.length) }
        model.onEvent(ReceiptScannerEvent.PhotoSelected(bytes))
    }

    fun selected(model: ReceiptScannerViewModel): NSData? = model.photoBytes()?.toData()

    suspend fun loadDetail(model: ReceiptDetailViewModel): NSData? = model.loadPhoto()?.toData()

    suspend fun loadPreview(model: TripReceiptsViewModel, id: String): NSData? = model.readPreview(id)?.toData()

    private fun ByteArray.toData(): NSData? =
        if (isEmpty()) null else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
}
