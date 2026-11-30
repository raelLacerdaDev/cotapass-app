package com.cotapass.feature.receipts

import androidx.lifecycle.viewModelScope
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.domain.ReceiptRepository
import com.cotapass.feature.receipts.ui.ReceiptDetailEffect
import com.cotapass.feature.receipts.ui.ReceiptDetailEvent
import com.cotapass.feature.receipts.ui.ReceiptDetailViewModel
import com.cotapass.feature.receipts.ui.TripReceiptsState
import com.cotapass.feature.receipts.ui.buildQuotaSummary
import com.cotapass.feature.receipts.ui.toListItem
import com.cotapass.feature.settings.domain.AppPreferences
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.ui.TripEntryMode
import com.cotapass.feature.trips.ui.TripListItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ReceiptDetailTest {
    @Test
    fun draftPreviewsThresholdCrossingBeforeSavingAndDeleteRequiresConfirmation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val target = receipt("target", "Loja", 10_001, ReceiptClassification.PERSONAL_USE_EXEMPT)
        val base = receipt("base", "Mercado", 50_000)
        val repository = InMemoryReceipts(listOf(target, base))
        val model = ReceiptDetailViewModel("trip", target.id, TripEntryMode.LAND, repository)
        try {
            runCurrent()
            model.onEvent(ReceiptDetailEvent.ClassificationChanged(ReceiptClassification.QUOTA))
            assertTrue(model.state.value.hasChanges)
            val impact = assertNotNull(model.state.value.impact)
            assertEquals("US$ 500,00", impact.beforeUsed)
            assertEquals("US$ 600,01", impact.afterUsed)
            assertEquals("US$ 0,00", impact.beforeTax)
            assertEquals("US$ 50,01", impact.afterTax)
            assertEquals(ReceiptClassification.PERSONAL_USE_EXEMPT, repository.receipts.value.first().classification)

            repository.failReclassification = true
            model.onEvent(ReceiptDetailEvent.Save)
            runCurrent()
            assertNotNull(model.state.value.actionError)
            assertTrue(model.state.value.hasChanges)

            repository.failReclassification = false
            model.onEvent(ReceiptDetailEvent.Save)
            runCurrent()
            assertFalse(model.state.value.hasChanges)
            assertEquals(ReceiptClassification.QUOTA, repository.receipts.value.first().classification)
            assertEquals("US$ 50,01", model.state.value.impact?.beforeTax)

            model.onEvent(ReceiptDetailEvent.ConfirmDelete)
            model.onEvent(ReceiptDetailEvent.RequestDelete)
            model.onEvent(ReceiptDetailEvent.CancelDelete)
            runCurrent()
            assertEquals(2, repository.receipts.value.size)
            model.onEvent(ReceiptDetailEvent.RequestDelete)
            model.onEvent(ReceiptDetailEvent.ConfirmDelete)
            runCurrent()
            assertEquals(listOf(base), repository.receipts.value)
            assertEquals(ReceiptDetailEffect.Deleted, model.effects.first())
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun declarationUsesAllNotesAndMatchesTheSummaryRegardlessOfVisibleRows() {
        val quota = receipt("a", "Loja\nSul", 55_001)
        val personal = receipt("b", "Farmácia", 12_000, ReceiptClassification.PERSONAL_USE_EXEMPT)
        val receipts = listOf(quota, personal)
        val state = TripReceiptsState(
            receipts = receipts.map { it.toListItem() },
            quota = buildQuotaSummary(TravelMode.LAND, receipts, AppPreferences()),
            isLoading = false,
            query = "sem resultados",
        )
        val trip = TripListItem("trip", "Viagem\nBuenos Aires", "Argentina", TripEntryMode.LAND, 20_000, 20_003, "USD")
        assertTrue(state.visibleReceipts.isEmpty())
        val preview = assertNotNull(state.declaration(trip)).text
        assertTrue(preview.contains("Viagem: Viagem Buenos Aires"))
        assertTrue(preview.contains("2024-10-04 a 2024-10-07"))
        assertTrue(preview.contains("Notas (2)"))
        assertTrue(preview.contains("Loja Sul"))
        assertTrue(preview.contains("Farmácia"))
        assertTrue(preview.contains("Imposto estimado: US\$ 25,01"))
        assertTrue(preview.contains("Uso pessoal isento"))
        assertNull(state.copy(isLoading = true).declaration(trip))
        assertNull(state.copy(quota = null).declaration(trip))
    }

    private fun receipt(
        id: String, merchant: String, cents: Long, category: ReceiptClassification = ReceiptClassification.QUOTA,
    ) = Receipt("trip", merchant, cents, "USD", cents, category, 20_000, id = id)

    private class InMemoryReceipts(initial: List<Receipt>) : ReceiptRepository {
        val receipts = MutableStateFlow(initial)
        var failReclassification = false

        override fun observeByTrip(tripId: String) = receipts

        override suspend fun insert(receipt: Receipt, photo: ByteArray) {
            receipts.value += receipt
        }

        override suspend fun reclassify(tripId: String, id: String, classification: ReceiptClassification): Boolean {
            check(!failReclassification)
            receipts.value = receipts.value.map { if (it.id == id) it.copy(classification = classification) else it }
            return true
        }

        override suspend fun delete(tripId: String, id: String): Boolean {
            receipts.value = receipts.value.filterNot { it.id == id }
            return true
        }

        override suspend fun readPhoto(tripId: String, id: String): ByteArray? = null
    }
}
