package com.cotapass.feature.settings.domain

import kotlinx.coroutines.flow.Flow

internal interface SettingsRepository {
    val preferences: Flow<AppPreferences>

    suspend fun setTheme(theme: AppTheme)

    suspend fun setDefaultEntryMode(mode: DefaultEntryMode)

    suspend fun setQuotaAlertEnabled(enabled: Boolean)

    suspend fun saveExchange(currency: DisplayCurrency, quote: ManualPtaxQuote?, eurRate: Long? = null)
}
