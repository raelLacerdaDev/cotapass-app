package com.cotapass.feature.receipts

import com.cotapass.feature.receipts.domain.ReceiptCurrency
import com.cotapass.feature.receipts.domain.ReceiptSuggestion
import com.cotapass.feature.receipts.domain.suggestReceiptFields
import kotlin.test.Test
import kotlin.test.assertEquals

class ReceiptTextParserTest {
    @Test
    fun findsMerchantAndExplicitTotalInLatinReceipt() {
        val text = """
            CUPOM FISCAL
            Mercado Bela Vista
            CNPJ 00.000.000/0001-00
            SUBTOTAL R$ 1.200,00
            IMPOSTO R$ 34,56
            VALOR TOTAL: R$ 1.234,56
            TROCO R$ 15,44
        """.trimIndent()
        assertEquals(ReceiptSuggestion("Mercado Bela Vista", "1234,56"), suggestReceiptFields(text, ReceiptCurrency.BRL))
    }

    @Test
    fun supportsDecimalConventionsAndTotalOnTheNextLine() {
        val usd = "COTA MARKET\nGRAND TOTAL\nUSD 1,234.50"
        val jpy = "COTA MARKET\nTOTAL JPY 2,500"
        val eur = "COTA MARKET\nIMPORTE TOTAL 1 234,50 €"
        val duplicate = "COTA MARKET\nTOTAL USD 24.90\nTOTAL DUE USD 24.90"
        assertEquals("1234,50", suggestReceiptFields(usd, ReceiptCurrency.USD).originalAmountText)
        assertEquals("2500", suggestReceiptFields(jpy, ReceiptCurrency.JPY).originalAmountText)
        assertEquals("1234,50", suggestReceiptFields(eur, ReceiptCurrency.EUR).originalAmountText)
        assertEquals("24,90", suggestReceiptFields(duplicate, ReceiptCurrency.USD).originalAmountText)
    }

    @Test
    fun leavesUnsafeSuggestionsBlank() {
        val noTotal = "COTA MARKET\nSUBTOTAL USD 30.00\nCHANGE USD 2.30"
        val conflicting = "COTA MARKET\nTOTAL USD 31.00\nTOTAL USD 32.00"
        val cases = listOf(noTotal, conflicting, "TOTAL EUR 31.00", "TOTAL USD -31.00", "TOTAL USD 999999999999999999")
        for (value in cases) {
            assertEquals("", suggestReceiptFields(value, ReceiptCurrency.USD).originalAmountText, value)
        }
        assertEquals(ReceiptSuggestion("", ""), suggestReceiptFields("\n ", ReceiptCurrency.USD))
        assertEquals("", suggestReceiptFields("TOTAL JPY 2,50", ReceiptCurrency.JPY).originalAmountText)
    }
}
