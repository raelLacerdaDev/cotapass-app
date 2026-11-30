package com.cotapass.feature.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.settings.data.DataStoreSettingsRepository
import com.cotapass.feature.settings.domain.AppPreferences
import com.cotapass.feature.settings.domain.AppTheme
import com.cotapass.feature.settings.domain.DefaultEntryMode
import com.cotapass.feature.settings.domain.DisplayCurrency
import com.cotapass.feature.settings.domain.ManualPtaxQuote
import com.cotapass.feature.settings.domain.OfficialPtaxQuote
import com.cotapass.feature.settings.domain.SettingsRepository
import com.cotapass.feature.settings.ui.CurrencySettingsEffect
import com.cotapass.feature.settings.ui.CurrencySettingsEvent
import com.cotapass.feature.settings.ui.CurrencySettingsViewModel
import com.cotapass.feature.settings.ui.PtaxRefreshStatus
import com.cotapass.feature.settings.ui.SettingsViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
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
import kotlinx.datetime.LocalDate
import okio.FileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsTest {
    @Test
    fun persistsAllPreferencesAndReloadsFromTheSameFile() = runBlocking {
        val path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "${Uuid.random()}.preferences_pb"
        val firstSession = SupervisorJob()
        val secondSession = SupervisorJob()
        val quote = ManualPtaxQuote(56_501, 20_000)
        try {
            withTimeout(15_000) {
                val repository = DataStoreSettingsRepository(
                    PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.Default + firstSession)) { path },
                )
                assertEquals(AppPreferences(), repository.preferences.first())
                val theme = async { repository.setTheme(AppTheme.DARK) }
                val mode = async { repository.setDefaultEntryMode(DefaultEntryMode.LAND) }
                val alert = async { repository.setQuotaAlertEnabled(false) }
                val exchange = async { repository.saveExchange(DisplayCurrency.EUR, quote, 9_250) }
                theme.await()
                mode.await()
                alert.await()
                exchange.await()
                firstSession.cancelAndJoin()

                val restored = DataStoreSettingsRepository(
                    PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.Default + secondSession)) { path },
                )
                val expected = AppPreferences(AppTheme.DARK, DisplayCurrency.EUR, DefaultEntryMode.LAND, quote, false, 9_250)
                assertEquals(expected, restored.preferences.first())
                restored.saveExchange(DisplayCurrency.USD, null, 9_250)
                assertEquals(expected.copy(displayCurrency = DisplayCurrency.USD, manualPtax = null), restored.preferences.first())
            }
        } finally {
            firstSession.cancelAndJoin()
            secondSession.cancelAndJoin()
            FileSystem.SYSTEM.delete(path, mustExist = false)
        }
    }

    @Test
    fun formValidatesAndCommitsTheDraftOnlyAfterSave() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = InMemorySettings()
        val model = CurrencySettingsViewModel(repository)
        try {
            runCurrent()
            model.onEvent(CurrencySettingsEvent.CurrencyChanged(DisplayCurrency.EUR))
            model.onEvent(CurrencySettingsEvent.RateChanged("5,6501"))
            assertEquals(AppPreferences(), repository.preferences.value)

            model.onEvent(CurrencySettingsEvent.Save(20_000))
            assertNotNull(model.state.value.error)
            assertEquals("5,6501", model.state.value.rateInput)

            model.onEvent(CurrencySettingsEvent.DateChanged(20_001))
            model.onEvent(CurrencySettingsEvent.Save(20_000))
            assertNotNull(model.state.value.error)
            assertFalse(model.state.value.isSaving)

            model.onEvent(CurrencySettingsEvent.DateChanged(20_000))
            for (invalidRate in listOf("0", "-5.65", "5.65001", "5,65.00", "99999999999999999999")) {
                model.onEvent(CurrencySettingsEvent.RateChanged(invalidRate))
                model.onEvent(CurrencySettingsEvent.Save(20_000))
                assertNotNull(model.state.value.error, invalidRate)
                assertEquals(0, repository.writes)
            }

            model.onEvent(CurrencySettingsEvent.RateChanged("5.6501"))
            model.onEvent(CurrencySettingsEvent.EurRateChanged("0,925"))
            model.onEvent(CurrencySettingsEvent.Save(20_000))
            model.onEvent(CurrencySettingsEvent.Save(20_000))
            assertTrue(model.state.value.isSaving)
            runCurrent()

            assertEquals(1, repository.writes)
            assertEquals(CurrencySettingsEffect.Saved, model.effects.first())
            assertEquals(DisplayCurrency.EUR, repository.preferences.value.displayCurrency)
            assertEquals(ManualPtaxQuote(56_501, 20_000), repository.preferences.value.manualPtax)
            assertEquals("5,6501", repository.preferences.value.manualPtax?.rateText)
            assertEquals(9_250L, repository.preferences.value.eurPerUsdTimesTenThousand)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun currencyChangesWithoutCreatingAQuoteAndClosingTheDraftDoesNotWrite() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = InMemorySettings()
        val closed = CurrencySettingsViewModel(repository)
        val confirmed = CurrencySettingsViewModel(repository)
        try {
            runCurrent()
            closed.onEvent(CurrencySettingsEvent.RateChanged("5,65"))
            closed.onEvent(CurrencySettingsEvent.DateChanged(20_000))
            closed.viewModelScope.cancel()
            runCurrent()
            assertEquals(0, repository.writes)

            confirmed.onEvent(CurrencySettingsEvent.CurrencyChanged(DisplayCurrency.USD))
            confirmed.onEvent(CurrencySettingsEvent.Save(20_000))
            runCurrent()
            assertEquals(CurrencySettingsEffect.Saved, confirmed.effects.first())
            assertEquals(DisplayCurrency.USD, repository.preferences.value.displayCurrency)
            assertNull(repository.preferences.value.manualPtax)
        } finally {
            closed.viewModelScope.cancel()
            confirmed.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun ptaxRefreshValidatesDateDeduplicatesAndReportsTheFallbackInUse() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = InMemorySettings()
        val clock = object : Clock {
            override fun now() = Instant.parse("2026-11-30T01:00:00Z")
        }
        val friday = LocalDate(2026, 11, 27).toEpochDays()
        val manual = ManualPtaxQuote(52_000, friday)
        repository.preferences.value = AppPreferences(manualPtax = manual)
        var failed = true
        var calls = 0
        val model = SettingsViewModel(repository, { day ->
            calls++
            check(!failed)
            OfficialPtaxQuote(55_430, day - 2, clock.now().toEpochMilliseconds()).also {
                repository.preferences.value = repository.preferences.value.copy(officialPtax = it)
            }
        }, clock)
        try {
            runCurrent()
            val today = model.ptaxTodayEpochDay()
            assertEquals(LocalDate(2026, 11, 29).toEpochDays(), today)
            model.refreshPtax(today + 1)
            assertEquals(PtaxRefreshStatus.INVALID_DATE, model.state.value.ptaxStatus)
            assertEquals(0, calls)
            model.refreshPtax(today)
            model.refreshPtax(today)
            runCurrent()
            assertEquals(1, calls)
            assertEquals(PtaxRefreshStatus.FAILED, model.state.value.ptaxStatus)
            assertTrue(model.state.value.ptaxMessage.orEmpty().contains("cotação manual"))

            failed = false
            model.refreshPtax(today)
            runCurrent()
            assertEquals(PtaxRefreshStatus.EARLIER, model.state.value.ptaxStatus)
            assertEquals(55_430L, model.state.value.preferences.brlRate)

            failed = true
            model.refreshPtax(today)
            runCurrent()
            assertTrue(model.state.value.ptaxMessage.orEmpty().contains("cotação oficial salva"))
            assertEquals(manual, model.state.value.preferences.manualPtax)
        } finally {
            model.viewModelScope.cancel()
            Dispatchers.resetMain()
        }
    }

    private class InMemorySettings : SettingsRepository {
        override val preferences = MutableStateFlow(AppPreferences())
        var writes = 0
            private set

        override suspend fun setTheme(theme: AppTheme) {
            preferences.value = preferences.value.copy(theme = theme)
        }

        override suspend fun setDefaultEntryMode(mode: DefaultEntryMode) {
            preferences.value = preferences.value.copy(defaultEntryMode = mode)
        }

        override suspend fun setQuotaAlertEnabled(enabled: Boolean) {
            preferences.value = preferences.value.copy(quotaAlertEnabled = enabled)
        }

        override suspend fun saveExchange(currency: DisplayCurrency, quote: ManualPtaxQuote?, eurRate: Long?) {
            writes++
            preferences.value = preferences.value.copy(displayCurrency = currency, manualPtax = quote, eurPerUsdTimesTenThousand = eurRate)
        }
    }
}
