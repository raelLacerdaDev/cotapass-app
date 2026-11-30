package com.cotapass.feature.receipts

import androidx.lifecycle.viewModelScope
import com.cotapass.feature.receipts.data.FakeReceiptScanner
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.domain.ReceiptRepository
import com.cotapass.feature.receipts.ui.ReceiptScannerEffect
import com.cotapass.feature.receipts.ui.ReceiptScannerEvent
import com.cotapass.feature.receipts.ui.ReceiptScannerViewModel
import com.cotapass.feature.receipts.ui.ScannerPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiptScannerTest {
    @Test
    fun fakeReadingAllowsReviewAndRequiresUsdEquivalentForForeignCurrency() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = RecordedReceipts()
        val model = ReceiptScannerViewModel("trip", "JPY", 20_000, repository, FakeReceiptScanner())
        try {
            model.onEvent(ReceiptScannerEvent.PhotoSelected(byteArrayOf(1)))
            assertEquals(ScannerPhase.READING, model.state.value.phase)
            runCurrent()
            assertEquals(ScannerPhase.REVIEW, model.state.value.phase)
            assertEquals("2500", model.state.value.originalAmount)
            assertEquals("Loja de demonstração", model.state.value.merchant)

            model.onEvent(ReceiptScannerEvent.AmountChanged("2500,10"))
            model.onEvent(ReceiptScannerEvent.Save)
            assertNotNull(model.state.value.error)
            model.onEvent(ReceiptScannerEvent.AmountChanged("2500"))
            model.onEvent(ReceiptScannerEvent.MerchantChanged("  Loja conferida  "))
            model.onEvent(ReceiptScannerEvent.Save)
            assertNotNull(model.state.value.error)
            assertTrue(repository.saved.isEmpty())

            model.onEvent(ReceiptScannerEvent.ClassificationChanged(ReceiptClassification.PERSONAL_USE_EXEMPT))
            model.onEvent(ReceiptScannerEvent.UsdAmountChanged("16.25"))
            model.onEvent(ReceiptScannerEvent.Save)
            model.onEvent(ReceiptScannerEvent.Save)
            runCurrent()

            val saved = repository.saved.single()
            assertEquals(2_500L, saved.originalAmountMinor)
            assertEquals(1_625L, saved.convertedAmountUsdCents)
            assertEquals("Loja conferida", saved.merchantName)
            assertEquals(ReceiptClassification.PERSONAL_USE_EXEMPT, saved.classification)
            assertEquals(ReceiptScannerEffect.Saved(saved.id), model.effects.first())
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    private class RecordedReceipts : ReceiptRepository {
        val saved = mutableListOf<Receipt>()

        override fun observeByTrip(tripId: String) = flowOf(emptyList<Receipt>())

        override suspend fun insert(receipt: Receipt, photo: ByteArray) {
            saved += receipt
        }

        override suspend fun reclassify(
            tripId: String, id: String, classification: ReceiptClassification,
        ): Boolean = false

        override suspend fun delete(tripId: String, id: String): Boolean = false

        override suspend fun readPhoto(tripId: String, id: String): ByteArray? = null
    }
}
