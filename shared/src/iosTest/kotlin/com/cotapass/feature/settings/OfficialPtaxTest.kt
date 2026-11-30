package com.cotapass.feature.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.cotapass.feature.settings.data.DataStoreOfficialPtaxRepository
import com.cotapass.feature.settings.data.DataStoreSettingsRepository
import com.cotapass.feature.settings.data.PtaxApi
import com.cotapass.feature.settings.data.PtaxClosing
import com.cotapass.feature.settings.data.parsePtaxClosing
import com.cotapass.feature.settings.domain.DisplayCurrency
import com.cotapass.feature.settings.domain.ManualPtaxQuote
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import okio.FileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlin.uuid.Uuid

class OfficialPtaxTest {
    @Test
    fun requestsLatestDailyClosingWithBcbDatesAndEscapedOrdering() = runTest {
        val requestDay = LocalDate(2026, 11, 29)
        val engine = MockEngine { request ->
            val url = request.url
            assertEquals("olinda.bcb.gov.br", url.host)
            assertTrue(url.toString().startsWith("https://"))
            assertTrue(url.toString().contains("CotacaoDolarPeriodo(dataInicial=@dataInicial,dataFinalCotacao=@dataFinalCotacao)"))
            assertEquals("'07-01-1994'", url.parameters["@dataInicial"])
            assertEquals("'11-29-2026'", url.parameters["@dataFinalCotacao"])
            assertEquals("1", url.parameters["\$top"])
            assertTrue(url.toString().contains("dataHoraCotacao%20desc"))
            respond(
                """{"value":[{"cotacaoCompra":5.54240,"cotacaoVenda":5.54300,"dataHoraCotacao":"2026-11-27 13:21:50.538969"}]}""",
            )
        }
        val client = HttpClient(engine)
        try {
            assertEquals(PtaxClosing(55_430, LocalDate(2026, 11, 27)), PtaxApi(client).closingOnOrBefore(requestDay))
        } finally {
            client.close()
        }
    }

    @Test
    fun separatesMissingDataFromInvalidPayloadAndHttpFailure() = runTest {
        val day = LocalDate(2026, 11, 29)
        assertNull(parsePtaxClosing("""{"value":[]}""", day))
        assertFails { parsePtaxClosing("""{"unrelated":[]}""", day) }
        assertFails {
            parsePtaxClosing("""{"value":[{"cotacaoVenda":5.6,"dataHoraCotacao":"2026-11-30 13:00:00.000"}]}""", day)
        }
        assertFails {
            parsePtaxClosing("""{"value":[{"cotacaoVenda":0,"dataHoraCotacao":"2026-11-27 13:00:00.000"}]}""", day)
        }
        val client = HttpClient(MockEngine { respond("{}", HttpStatusCode.ServiceUnavailable) })
        try {
            assertFailsWith<IllegalStateException> { PtaxApi(client).closingOnOrBefore(day) }
        } finally {
            client.close()
        }
    }

    @Test
    fun preservesManualAndLastSuccessfulPtaxAcrossFailedRefreshAndReopen() = runBlocking {
        val path = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "${Uuid.random()}.preferences_pb"
        val firstSession = SupervisorJob()
        val secondSession = SupervisorJob()
        val manual = ManualPtaxQuote(52_000, LocalDate(2026, 11, 25).toEpochDays())
        val requested = LocalDate(2026, 11, 29).toEpochDays()
        val receivedAt = Instant.parse("2026-11-29T14:25:00Z")
        try {
            withTimeout(15_000) {
                val store = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.Default + firstSession)) { path }
                val settings = DataStoreSettingsRepository(store)
                settings.saveExchange(DisplayCurrency.BRL, manual, 9_250)
                var response: PtaxClosing? = PtaxClosing(55_430, LocalDate(2026, 11, 27))
                var offline = false
                var now = receivedAt
                val ptax = DataStoreOfficialPtaxRepository(store, {
                    check(!offline)
                    response
                }) { now }
                val quote = assertNotNull(ptax.refresh(requested))
                assertEquals("29/11/2026 às 11:25 (Brasília)", quote.updatedAtText)
                assertEquals(quote, settings.preferences.first().officialPtax)
                assertEquals(manual, settings.preferences.first().manualPtax)
                assertEquals(55_430L, settings.preferences.first().brlRate)

                now = Instant.parse("2026-11-30T14:25:00Z")
                response = null
                assertNull(ptax.refresh(requested))
                offline = true
                assertFailsWith<IllegalStateException> { ptax.refresh(requested) }
                firstSession.cancelAndJoin()

                val restored = PreferenceDataStoreFactory.createWithPath(scope = CoroutineScope(Dispatchers.Default + secondSession)) { path }
                val preferences = DataStoreSettingsRepository(restored).preferences.first()
                assertEquals(quote, preferences.officialPtax)
                assertEquals(receivedAt.toEpochMilliseconds(), preferences.officialPtax?.updatedAtEpochMillis)
                assertEquals(manual, preferences.manualPtax)
                assertEquals(9_250L, preferences.eurPerUsdTimesTenThousand)
            }
        } finally {
            firstSession.cancelAndJoin()
            secondSession.cancelAndJoin()
            FileSystem.SYSTEM.delete(path, mustExist = false)
        }
    }
}
