package com.cotapass.feature.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.settings.domain.AppPreferences
import com.cotapass.feature.settings.domain.AppTheme
import com.cotapass.feature.settings.domain.DefaultEntryMode
import com.cotapass.feature.settings.domain.OfficialPtaxRepository
import com.cotapass.feature.settings.domain.SettingsRepository
import com.cotapass.feature.settings.domain.brasiliaTimeZone
import com.cotapass.feature.settings.domain.firstBrlDay
import kotlinx.datetime.toLocalDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock

enum class PtaxRefreshStatus(val isError: Boolean = false) {
    IDLE, REFRESHING, UPDATED, EARLIER, NO_CLOSING(true), FAILED(true), INVALID_DATE(true),
}

data class SettingsState(
    val preferences: AppPreferences = AppPreferences(),
    val isLoading: Boolean = true,
    val isUpdating: Boolean = false,
    val loadError: String? = null,
    val writeError: String? = null,
    val ptaxStatus: PtaxRefreshStatus = PtaxRefreshStatus.IDLE,
) {
    val ptaxMessage: String?
        get() = when (ptaxStatus) {
            PtaxRefreshStatus.IDLE, PtaxRefreshStatus.REFRESHING -> null
            PtaxRefreshStatus.UPDATED -> "Cotação oficial atualizada."
            PtaxRefreshStatus.EARLIER -> "Sem fechamento na data escolhida. Foi usado o boletim anterior."
            PtaxRefreshStatus.INVALID_DATE -> "Escolha uma data entre julho de 1994 e hoje em Brasília."
            PtaxRefreshStatus.NO_CLOSING, PtaxRefreshStatus.FAILED -> {
                val problem = if (ptaxStatus == PtaxRefreshStatus.FAILED) {
                    "Não foi possível atualizar a PTAX."
                } else {
                    "O Banco Central não retornou um fechamento para essa data."
                }
                val fallback = when {
                    preferences.officialPtax != null -> "Exibindo a última cotação oficial salva."
                    preferences.manualPtax != null -> "Exibindo a cotação manual."
                    else -> "A conversão para BRL está indisponível."
                }
                "$problem $fallback"
            }
        }
}

class SettingsViewModel internal constructor(
    private val repository: SettingsRepository,
    private val ptax: OfficialPtaxRepository,
    private val clock: Clock = Clock.System,
) : ViewModel() {
    private val mutableState = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = mutableState.asStateFlow()
    private var observation: Job? = null

    init {
        retry()
    }

    fun retry() {
        observation?.cancel()
        mutableState.update { it.copy(isLoading = true, loadError = null) }
        observation = viewModelScope.launch {
            try {
                repository.preferences.collect { preferences ->
                    mutableState.update { it.copy(preferences = preferences, isLoading = false) }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update { it.copy(isLoading = false, loadError = "Não foi possível carregar os ajustes.") }
            }
        }
    }

    fun ptaxTodayEpochDay(): Long = clock.now().toLocalDateTime(brasiliaTimeZone).date.toEpochDays()

    fun refreshPtax(requestedEpochDay: Long) {
        val current = state.value
        if (current.isLoading || current.loadError != null || current.ptaxStatus == PtaxRefreshStatus.REFRESHING) return
        if (requestedEpochDay !in firstBrlDay.toEpochDays()..ptaxTodayEpochDay()) {
            mutableState.update { it.copy(ptaxStatus = PtaxRefreshStatus.INVALID_DATE) }
            return
        }
        mutableState.update { it.copy(ptaxStatus = PtaxRefreshStatus.REFRESHING) }
        viewModelScope.launch {
            val status = try {
                val quote = ptax.refresh(requestedEpochDay)
                when {
                    quote == null -> PtaxRefreshStatus.NO_CLOSING
                    quote.referenceEpochDay < requestedEpochDay -> PtaxRefreshStatus.EARLIER
                    else -> PtaxRefreshStatus.UPDATED
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                PtaxRefreshStatus.FAILED
            }
            mutableState.update { it.copy(ptaxStatus = status) }
        }
    }

    fun setTheme(theme: AppTheme) = write { repository.setTheme(theme) }

    fun setDefaultEntryMode(mode: DefaultEntryMode) = write { repository.setDefaultEntryMode(mode) }

    fun setQuotaAlertEnabled(enabled: Boolean) = write { repository.setQuotaAlertEnabled(enabled) }

    private fun write(update: suspend () -> Unit) {
        val current = mutableState.value
        if (current.isLoading || current.isUpdating || current.loadError != null) return
        mutableState.update { it.copy(isUpdating = true, writeError = null) }
        viewModelScope.launch {
            try {
                update()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.update { it.copy(writeError = "Não foi possível salvar o ajuste.") }
            } finally {
                mutableState.update { it.copy(isUpdating = false) }
            }
        }
    }
}
