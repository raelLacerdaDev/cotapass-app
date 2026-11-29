package com.cotapass.feature.settings.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cotapass.feature.settings.domain.AppPreferences
import com.cotapass.feature.settings.domain.AppTheme
import com.cotapass.feature.settings.domain.DefaultEntryMode
import com.cotapass.feature.settings.domain.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsState(
    val preferences: AppPreferences = AppPreferences(),
    val isLoading: Boolean = true,
    val isUpdating: Boolean = false,
    val loadError: String? = null,
    val writeError: String? = null,
)

class SettingsViewModel internal constructor(private val repository: SettingsRepository) : ViewModel() {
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
