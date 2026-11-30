package com.cotapass.feature.receipts

import androidx.lifecycle.viewModelScope
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.domain.ReceiptRepository
import com.cotapass.feature.receipts.domain.ReceiptSuggestion
import com.cotapass.feature.receipts.ui.ReceiptScannerEffect
import com.cotapass.feature.receipts.ui.ReceiptScannerEvent
import com.cotapass.feature.receipts.ui.ReceiptScannerViewModel
import com.cotapass.feature.receipts.ui.ScannerPhase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiptScannerTest {
    @Test
    fun fakeReadingAllowsReviewAndRequiresUsdEquivalentForForeignCurrency() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = RecordedReceipts()
        val model = ReceiptScannerViewModel("trip", "JPY", 20_000, repository) { _, _ ->
            ReceiptSuggestion("Loja de demonstração", "2500")
        }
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

    @Test
    fun failedRecognitionRetainsPhotoAndAllowsManualSave() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = RecordedReceipts()
        val model = ReceiptScannerViewModel("trip", "USD", 20_000, repository) { _, _ ->
            error("Falha do motor de reconhecimento")
        }
        val photo = byteArrayOf(1, 2, 3)
        try {
            model.onEvent(ReceiptScannerEvent.PhotoSelected(photo))
            runCurrent()
            assertEquals(ScannerPhase.REVIEW, model.state.value.phase)
            assertNotNull(model.state.value.error)
            assertContentEquals(photo, model.photoBytes())
            model.onEvent(ReceiptScannerEvent.MerchantChanged("Loja manual"))
            model.onEvent(ReceiptScannerEvent.AmountChanged("12,40"))
            model.onEvent(ReceiptScannerEvent.Save)
            runCurrent()
            assertEquals(1_240L, repository.saved.single().convertedAmountUsdCents)
            assertContentEquals(photo, repository.savedPhoto)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun cancelReadingIgnoresLateSuggestionAndLeavesManualFieldsAvailable() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val pending = CompletableDeferred<ReceiptSuggestion>()
        val model = ReceiptScannerViewModel("trip", "USD", 20_000, RecordedReceipts()) { _, _ ->
            withContext(NonCancellable) { pending.await() }
        }
        val photo = byteArrayOf(4, 5)
        try {
            model.onEvent(ReceiptScannerEvent.PhotoSelected(photo))
            runCurrent()
            model.onEvent(ReceiptScannerEvent.CancelReading)
            assertEquals(ScannerPhase.REVIEW, model.state.value.phase)
            assertContentEquals(photo, model.photoBytes())
            model.onEvent(ReceiptScannerEvent.MerchantChanged("Nome manual"))

            pending.complete(ReceiptSuggestion("Sugestão atrasada", "999,99"))
            runCurrent()
            assertEquals("Nome manual", model.state.value.merchant)
            assertEquals("", model.state.value.originalAmount)
        } finally {
            pending.complete(ReceiptSuggestion("", ""))
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun partialRecognitionSuggestsOnlyTheFieldsItFound() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val model = ReceiptScannerViewModel("trip", "USD", 20_000, RecordedReceipts()) { _, _ ->
            ReceiptSuggestion("Loja", "")
        }
        try {
            model.onEvent(ReceiptScannerEvent.PhotoSelected(byteArrayOf(6)))
            runCurrent()
            assertEquals(ScannerPhase.REVIEW, model.state.value.phase)
            assertEquals("Loja", model.state.value.merchant)
            assertEquals("", model.state.value.originalAmount)
            assertNotNull(model.state.value.error)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    private class RecordedReceipts : ReceiptRepository {
        val saved = mutableListOf<Receipt>()
        var savedPhoto: ByteArray? = null
            private set

        override fun observeByTrip(tripId: String) = flowOf(emptyList<Receipt>())

        override suspend fun insert(receipt: Receipt, photo: ByteArray) {
            saved += receipt
            savedPhoto = photo.copyOf()
        }

        override suspend fun reclassify(
            tripId: String, id: String, classification: ReceiptClassification,
        ): Boolean = false

        override suspend fun delete(tripId: String, id: String): Boolean = false

        override suspend fun readPhoto(tripId: String, id: String): ByteArray? = null
    }
}
