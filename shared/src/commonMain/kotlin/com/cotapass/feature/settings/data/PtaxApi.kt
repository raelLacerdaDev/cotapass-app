package com.cotapass.feature.settings.data

import com.cotapass.feature.settings.domain.firstBrlDay
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.accept
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal fun <T : HttpClientEngineConfig> ptaxHttpClient(engine: HttpClientEngineFactory<T>): HttpClient =
    HttpClient(engine) {
        expectSuccess = true
        followRedirects = false
        install(HttpTimeout) {
            connectTimeoutMillis = 5_000
            requestTimeoutMillis = 12_000
            socketTimeoutMillis = 8_000
        }
    }

internal data class PtaxClosing(val rateScaled: Long, val referenceDay: LocalDate)

internal fun interface PtaxClosingSource {
    suspend fun closingOnOrBefore(requestedDay: LocalDate): PtaxClosing?
}

internal class PtaxApi(private val client: HttpClient) : PtaxClosingSource {
    override suspend fun closingOnOrBefore(requestedDay: LocalDate): PtaxClosing? {
        require(requestedDay >= firstBrlDay)
        val response = client.get(PTAX_PERIOD) {
            accept(ContentType.Application.Json)
            parameter("@dataInicial", "'${firstBrlDay.forBcb()}'")
            parameter("@dataFinalCotacao", "'${requestedDay.forBcb()}'")
            url {
                encodedParameters.append("%24select", "cotacaoVenda,dataHoraCotacao")
                encodedParameters.append("%24orderby", "dataHoraCotacao%20desc")
                encodedParameters.append("%24top", "1")
                encodedParameters.append("%24format", "json")
            }
        }
        check(response.status.value in 200..299)
        return parsePtaxClosing(response.bodyAsText(), requestedDay)
    }
}

private const val PTAX_PERIOD = "https://olinda.bcb.gov.br/olinda/servico/PTAX/versao/v1/odata/" +
    "CotacaoDolarPeriodo(dataInicial=@dataInicial,dataFinalCotacao=@dataFinalCotacao)"

private fun LocalDate.forBcb(): String {
    val (year, month, day) = toString().split('-')
    return "$month-$day-$year"
}

private val bcbDecimal = Regex("""([0-9]+)(?:\.([0-9]+))?""")

internal fun parsePtaxClosing(body: String, requestedDay: LocalDate): PtaxClosing? {
    val entries = Json.parseToJsonElement(body).jsonObject.getValue("value").jsonArray
    return entries.map { element ->
        val row = element.jsonObject
        val rawDate = row.getValue("dataHoraCotacao").jsonPrimitive.content
        val date = LocalDate.parse(rawDate.take(10))
        require(date in firstBrlDay..requestedDay)
        val amount = row.getValue("cotacaoVenda").jsonPrimitive.content
        val parts = requireNotNull(bcbDecimal.matchEntire(amount)).groupValues
        val fraction = parts[2].trimEnd('0')
        require(fraction.length <= 4)
        val scaled = (parts[1].trimStart('0') + fraction.padEnd(4, '0')).toLong()
        require(scaled > 0)
        PtaxClosing(scaled, date)
    }.maxByOrNull { it.referenceDay }
}
