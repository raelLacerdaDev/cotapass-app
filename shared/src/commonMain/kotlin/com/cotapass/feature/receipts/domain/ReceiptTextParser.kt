package com.cotapass.feature.receipts.domain

private val totalLine = Regex(
    """^(?:VALOR TOTAL|IMPORTE TOTAL|GRAND TOTAL|AMOUNT DUE|TOTAL(?: A PAGAR| GERAL| DA COMPRA| PAGO| DUE| AMOUNT)?)\b\s*[:=]?\s*(.*)$""",
    RegexOption.IGNORE_CASE,
)
private val amountLine = Regex(
    """^(?:(USD|BRL|EUR|GBP|JPY|US[$]|R[$]|[$€£¥￥])\s*)?([0-9][0-9., ]*?)(?:\s*(USD|BRL|EUR|GBP|JPY|US[$]|R[$]|[$€£¥￥]))?$""",
    RegexOption.IGNORE_CASE,
)
private val nonMerchant = Regex(
    """^(?:TOTAL|SUB[ -]?TOTAL|TAX|IMPOSTO|TROCO|CHANGE|CASH|DINHEIRO|CART[AÃ]O|DATE|DATA|CNPJ|CPF|NIF|VAT|TEL|WWW|HTTP|RUA|AVENIDA|STREET|QUANTITY|QTD|RECEIPT|INVOICE|CUPOM|NOTA FISCAL|DOCUMENTO AUXILIAR|DANFE|FACTURA|TICKET|THANK YOU|OBRIGAD[OA])\b""",
    RegexOption.IGNORE_CASE,
)
private val spaced = Regex("\\s+")
private val digits = Regex("[0-9]+")

internal fun suggestReceiptFields(text: String, currency: ReceiptCurrency): ReceiptSuggestion {
    val lines = text.lineSequence().map { it.trim().replace(spaced, " ") }.filter { it.isNotEmpty() }.toList()
    val merchant = lines.take(6).firstOrNull { line ->
        line.length in 3..65 && line.first().isLetter() && line.count(Char::isLetter) >= 3 &&
            !nonMerchant.containsMatchIn(line) && !totalLine.matches(line)
    }.orEmpty()
    val totals = lines.mapIndexedNotNull { index, line ->
        val total = totalLine.matchEntire(line)?.groupValues?.get(1) ?: return@mapIndexedNotNull null
        val raw = total.ifBlank { lines.getOrNull(index + 1).orEmpty() }
        normalizeTotal(raw, currency)
    }.distinct()
    return ReceiptSuggestion(merchant, totals.singleOrNull().orEmpty())
}

private fun normalizeTotal(raw: String, currency: ReceiptCurrency): String? {
    val match = amountLine.matchEntire(raw) ?: return null
    val (prefix, number, suffix) = match.destructured
    if (!listOf(prefix, suffix).all { it.isEmpty() || currency.accepts(it.uppercase()) }) return null

    val decimalAt = number.indexOfLast { it == '.' || it == ',' }
    val fraction = number.substring(decimalAt + 1)
    val hasDecimal = decimalAt >= 0 && fraction.length in 1..2
    if (hasDecimal && (currency.fractionDigits == 0 || !digits.matches(fraction))) return null
    val whole = if (hasDecimal) number.substring(0, decimalAt) else number
    val separator = whole.firstOrNull { !it.isDigit() }
    val groups = if (separator == null) listOf(whole) else whole.split(separator)
    if (hasDecimal && separator == number[decimalAt]) return null
    if (groups.any { !digits.matches(it) }) return null
    if (separator != null && (groups.first().length !in 1..3 || groups.drop(1).any { it.length != 3 })) return null

    val ungrouped = groups.joinToString("").trimStart('0').ifEmpty { "0" }
    val minor = (ungrouped + (if (hasDecimal) fraction else "").padEnd(currency.fractionDigits, '0')).toLongOrNull()
    if (minor == null || minor == 0L) return null
    return if (hasDecimal) "$ungrouped,${fraction.padEnd(currency.fractionDigits, '0')}" else ungrouped
}

private fun ReceiptCurrency.accepts(marker: String): Boolean = marker == code || when (this) {
    ReceiptCurrency.USD -> marker == "US$" || marker == "$"
    ReceiptCurrency.BRL -> marker == "R$"
    ReceiptCurrency.EUR -> marker == "€"
    ReceiptCurrency.GBP -> marker == "£"
    ReceiptCurrency.JPY -> marker == "¥" || marker == "￥"
}
