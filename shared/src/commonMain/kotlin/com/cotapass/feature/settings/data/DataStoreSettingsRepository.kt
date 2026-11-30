package com.cotapass.feature.settings.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.cotapass.feature.settings.domain.AppPreferences
import com.cotapass.feature.settings.domain.AppTheme
import com.cotapass.feature.settings.domain.DefaultEntryMode
import com.cotapass.feature.settings.domain.DisplayCurrency
import com.cotapass.feature.settings.domain.ManualPtaxQuote
import com.cotapass.feature.settings.domain.SettingsRepository
import kotlinx.coroutines.flow.map

internal class DataStoreSettingsRepository(
    private val store: DataStore<Preferences>,
) : SettingsRepository {
    override val preferences = store.data.map { saved ->
        val rate = saved[PTAX_RATE]
        val day = saved[PTAX_DAY]
        AppPreferences(
            theme = AppTheme.entries.firstOrNull { it.name == saved[THEME] } ?: AppTheme.SYSTEM,
            displayCurrency = DisplayCurrency.entries.firstOrNull { it.code == saved[CURRENCY] }
                ?: DisplayCurrency.BRL,
            defaultEntryMode = DefaultEntryMode.entries.firstOrNull { it.name == saved[ENTRY_MODE] }
                ?: DefaultEntryMode.AIR,
            manualPtax = if (rate != null && rate > 0 && day != null) ManualPtaxQuote(rate, day) else null,
            quotaAlertEnabled = saved[QUOTA_ALERT] ?: true,
            eurPerUsdTimesTenThousand = saved[EUR_RATE]?.takeIf { it > 0 },
            officialPtax = saved.officialPtaxQuote(),
        )
    }

    override suspend fun setTheme(theme: AppTheme) {
        store.edit { it[THEME] = theme.name }
    }

    override suspend fun setDefaultEntryMode(mode: DefaultEntryMode) {
        store.edit { it[ENTRY_MODE] = mode.name }
    }

    override suspend fun setQuotaAlertEnabled(enabled: Boolean) {
        store.edit { it[QUOTA_ALERT] = enabled }
    }

    override suspend fun saveExchange(currency: DisplayCurrency, quote: ManualPtaxQuote?, eurRate: Long?) {
        store.edit { preferences ->
            preferences[CURRENCY] = currency.code
            if (eurRate == null) preferences.remove(EUR_RATE) else preferences[EUR_RATE] = eurRate
            if (quote == null) {
                preferences.remove(PTAX_RATE)
                preferences.remove(PTAX_DAY)
            } else {
                preferences[PTAX_RATE] = quote.brlPerUsdTimesTenThousand
                preferences[PTAX_DAY] = quote.referenceEpochDay
            }
        }
    }

    private companion object {
        val THEME = stringPreferencesKey("app_theme")
        val CURRENCY = stringPreferencesKey("display_currency")
        val ENTRY_MODE = stringPreferencesKey("default_entry_mode")
        val PTAX_RATE = longPreferencesKey("manual_ptax_rate_scaled")
        val PTAX_DAY = longPreferencesKey("manual_ptax_reference_epoch_day")
        val EUR_RATE = longPreferencesKey("manual_eur_per_usd_scaled")
        val QUOTA_ALERT = booleanPreferencesKey("quota_alert_enabled")
    }
}
