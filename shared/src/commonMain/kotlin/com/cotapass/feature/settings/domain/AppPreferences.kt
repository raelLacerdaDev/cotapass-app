package com.cotapass.feature.settings.domain

enum class AppTheme(val label: String) {
    SYSTEM("Sistema"),
    LIGHT("Claro"),
    DARK("Escuro"),
}

enum class DisplayCurrency(val code: String) {
    BRL("BRL"),
    USD("USD"),
    EUR("EUR"),
}

enum class DefaultEntryMode(val label: String) {
    AIR("Aérea"),
    LAND("Terrestre"),
}

data class ManualPtaxQuote(
    val brlPerUsdTimesTenThousand: Long,
    val referenceEpochDay: Long,
) {
    init {
        require(brlPerUsdTimesTenThousand > 0)
    }

    val rateText: String
        get() = brlPerUsdTimesTenThousand.formatExchangeRate()
}

data class AppPreferences(
    val theme: AppTheme = AppTheme.SYSTEM,
    val displayCurrency: DisplayCurrency = DisplayCurrency.BRL,
    val defaultEntryMode: DefaultEntryMode = DefaultEntryMode.AIR,
    val manualPtax: ManualPtaxQuote? = null,
    val quotaAlertEnabled: Boolean = true,
    val eurPerUsdTimesTenThousand: Long? = null,
    val officialPtax: OfficialPtaxQuote? = null,
) {
    val brlRate: Long? get() = officialPtax?.brlPerUsdTimesTenThousand ?: manualPtax?.brlPerUsdTimesTenThousand
    val brlReferenceDay: Long? get() = officialPtax?.referenceEpochDay ?: manualPtax?.referenceEpochDay
}


internal fun Long.formatExchangeRate(): String {
    val whole = this / 10_000
    val fraction = (this % 10_000).toString().padStart(4, '0').trimEnd('0').padEnd(2, '0')
    return "$whole,$fraction"
}
