package com.cotapass.feature.receipts

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.receipts.data.DataStoreReceiptFilters
import com.cotapass.feature.receipts.domain.Receipt
import com.cotapass.feature.receipts.domain.ReceiptClassification
import com.cotapass.feature.receipts.domain.ReceiptFiltersRepository
import com.cotapass.feature.receipts.domain.SavedReceiptFilter
import com.cotapass.feature.receipts.ui.NewReceiptFilterEffect
import com.cotapass.feature.receipts.ui.NewReceiptFilterEvent
import com.cotapass.feature.receipts.ui.NewReceiptFilterViewModel
import com.cotapass.feature.receipts.ui.ReceiptFilterMode
import com.cotapass.feature.receipts.ui.ReceiptListItem
import com.cotapass.feature.receipts.ui.TripReceiptsState
import com.cotapass.feature.receipts.ui.buildQuotaSummary
import com.cotapass.feature.settings.domain.AppPreferences
import com.cotapass.feature.settings.domain.DisplayCurrency
import com.cotapass.feature.settings.domain.ManualPtaxQuote
import com.cotapass.feature.settings.domain.OfficialPtaxQuote
import com.cotapass.feature.trips.domain.TravelMode
import com.cotapass.feature.trips.domain.calculateTripQuota
import com.cotapass.feature.trips.domain.convertUsdCents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okio.FileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

class TripSummaryTest {
    @Test
    fun thresholdsAndTaxUseOnlyPurchasesSubjectToQuota() {
        val personal = receipt(60_000, ReceiptClassification.PERSONAL_USE_EXEMPT)
        for ((mode, limit) in listOf(TravelMode.AIR to 100_000L, TravelMode.LAND to 50_000L)) {
            fun quota(cents: Long) = calculateTripQuota(mode, listOf(receipt(cents), personal))
            val empty = calculateTripQuota(mode, emptyList())
            assertEquals(limit, empty.available)
            assertEquals(0L, empty.total)
            assertFalse(quota(limit * 4 / 5 - 1).reachedAlert)
            assertTrue(quota(limit * 4 / 5).reachedAlert)
            assertEquals(0L, quota(limit).estimatedTax)
            val exceeded = quota(limit + 1)
            assertEquals(0L, exceeded.available)
            assertEquals(1L, exceeded.excess)
            assertEquals(1L, exceeded.estimatedTax)
            assertEquals(60_000L, exceeded.personalUse)
            assertEquals(limit + 60_001, exceeded.total)
            assertEquals(2L, quota(limit + 3).estimatedTax)
        }
    }

    @Test
    fun conversionsRespectCurrencyPreferenceAndKeepUsdAvailable() {
        val receipts = listOf(receipt(80_000))
        val brl = AppPreferences(manualPtax = ManualPtaxQuote(56_500, 20_000))
        val summary = buildQuotaSummary(TravelMode.AIR, receipts, brl)
        assertEquals("US$ 800,00", summary.amounts[2].usd)
        assertEquals("R$ 4.520,00", summary.amounts[2].converted)
        assertEquals(20_000L, summary.referenceDay)
        assertNotNull(summary.alert)
        assertNull(buildQuotaSummary(TravelMode.AIR, receipts, brl.copy(quotaAlertEnabled = false)).alert)

        val official = brl.copy(officialPtax = OfficialPtaxQuote(55_430, 20_010, 20_011 * 86_400_000L))
        val officialSummary = buildQuotaSummary(TravelMode.AIR, receipts, official)
        assertEquals("R$ 4.434,40", officialSummary.amounts[2].converted)
        assertEquals("US$ 800,00", officialSummary.amounts[2].usd)
        assertEquals(20_010L, officialSummary.referenceDay)
        assertNotNull(officialSummary.exchangeUpdatedAt)

        val eur = official.copy(displayCurrency = DisplayCurrency.EUR)
        val missing = buildQuotaSummary(TravelMode.AIR, receipts, eur)
        assertNull(missing.amounts[2].converted)
        assertNotNull(missing.exchangeNote)
        val converted = buildQuotaSummary(TravelMode.AIR, receipts, eur.copy(eurPerUsdTimesTenThousand = 9_250))
        assertEquals("€ 740,00", converted.amounts[2].converted)
        assertNull(converted.referenceDay)
        val usd = buildQuotaSummary(TravelMode.AIR, receipts, brl.copy(displayCurrency = DisplayCurrency.USD))
        assertNull(usd.amounts[2].converted)
        assertNull(usd.exchangeNote)
    }

    @Test
    fun halfUpConversionAndExtremeAmounts() {
        assertEquals(2L, convertUsdCents(1, 15_000))
        assertEquals(1L, convertUsdCents(1, 14_999))
        assertEquals(Long.MAX_VALUE, convertUsdCents(Long.MAX_VALUE, 10_000))
        assertFailsWith<IllegalArgumentException> { convertUsdCents(Long.MAX_VALUE, 10_001) }
        assertFailsWith<IllegalArgumentException> {
            calculateTripQuota(TravelMode.AIR, listOf(receipt(Long.MAX_VALUE), receipt(1)))
        }
    }

    @Test
    fun searchCombinesWithClassificationsAndInclusiveCustomMinimum() {
        val first = listItem("1", "Loja Centro", 10_000)
        val second = listItem("2", "Loja Norte", 9_999)
        val third = listItem("3", "Loja Centro", 12_000, ReceiptClassification.PERSONAL_USE_EXEMPT)
        val fourth = listItem("4", "Outlet", 20_000)
        val custom = SavedReceiptFilter("filter", "Compras na loja", "loja", 10_000)
        val state = TripReceiptsState(receipts = listOf(first, second, third, fourth), savedFilters = listOf(custom))
        assertEquals(listOf(first, second), state.copy(query = "Loja", filterMode = ReceiptFilterMode.QUOTA).visibleReceipts)
        assertEquals(listOf(third), state.copy(query = "USO PESSOAL", filterMode = ReceiptFilterMode.PERSONAL).visibleReceipts)
        assertEquals(listOf(first, third), state.copy(query = " USD ", activeFilterId = custom.id).visibleReceipts)
        assertTrue(state.copy(query = "Sem resultados").visibleReceipts.isEmpty())
        assertEquals(4, state.receipts.size)
    }

    @Test
    fun savedFiltersSurviveReopeningAndCanBeRemoved() = runBlocking {
        val path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "${Uuid.random()}.preferences_pb"
        val firstSession = SupervisorJob()
        val secondSession = SupervisorJob()
        val filter = SavedReceiptFilter("saved", "Compras", "Loja", 2_000)
        try {
            withTimeout(15_000) {
                val first = DataStoreReceiptFilters(
                    PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.Default + firstSession)) { path },
                )
                first.add(filter)
                firstSession.cancelAndJoin()
                val restored = DataStoreReceiptFilters(
                    PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.Default + secondSession)) { path },
                )
                assertEquals(listOf(filter), restored.filters.first())
                restored.delete(filter.id)
                assertEquals(emptyList(), restored.filters.first())
            }
        } finally {
            firstSession.cancelAndJoin()
            secondSession.cancelAndJoin()
            FileSystem.SYSTEM.delete(path, mustExist = false)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun filterFormValidatesBeforeWritingAndEmitsItsSavedIdOnce() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = object : ReceiptFiltersRepository {
            override val filters = MutableStateFlow<List<SavedReceiptFilter>>(emptyList())
            override suspend fun add(filter: SavedReceiptFilter) { filters.value += filter }
            override suspend fun delete(id: String) { filters.value = filters.value.filterNot { it.id == id } }
        }
        val model = NewReceiptFilterViewModel(repository)
        try {
            model.onEvent(NewReceiptFilterEvent.Save)
            assertNotNull(model.state.value.error)
            model.onEvent(NewReceiptFilterEvent.NameChanged("  Loja  "))
            model.onEvent(NewReceiptFilterEvent.Save)
            assertNotNull(model.state.value.error)
            model.onEvent(NewReceiptFilterEvent.MinimumChanged("10,005"))
            model.onEvent(NewReceiptFilterEvent.Save)
            assertNotNull(model.state.value.error)
            assertTrue(repository.filters.value.isEmpty())

            model.onEvent(NewReceiptFilterEvent.MinimumChanged("10,05"))
            model.onEvent(NewReceiptFilterEvent.Save)
            model.onEvent(NewReceiptFilterEvent.Save)
            runCurrent()
            val filter = repository.filters.value.single()
            assertEquals("Loja", filter.name)
            assertEquals(1_005L, filter.minimumUsdCents)
            assertEquals(NewReceiptFilterEffect.Saved(filter.id), model.effects.first())
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    private fun receipt(cents: Long, kind: ReceiptClassification = ReceiptClassification.QUOTA) =
        Receipt("trip", "Loja", cents, "USD", cents, kind, 20_000)

    private fun listItem(id: String, merchant: String, cents: Long, kind: ReceiptClassification = ReceiptClassification.QUOTA) =
        ReceiptListItem(id, merchant, "", kind.label, 20_000, false, kind, cents, "USD")
}
