package com.js.nowakelock.ui.screens.modulecheck

import androidx.lifecycle.ViewModel
import com.js.nowakelock.BasicApp
import com.js.nowakelock.data.db.UiStatisticsStore
import com.js.nowakelock.data.provider.ProviderMethod
import androidx.lifecycle.viewModelScope
import com.js.nowakelock.data.model.CheckStatus
import com.js.nowakelock.data.model.ModuleCheckResult
import com.js.nowakelock.data.repository.modulecheck.ModuleCheckRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI state for the module check screen
 */
data class ModuleCheckUiState(
    val isLoading: Boolean = false,
    val result: ModuleCheckResult? = null,
    val error: String? = null,
    val reloading: Boolean = false,
    val reloadReport: com.js.nowakelock.data.config.CodeReloadReport? = null,
    val ram: RamCaptureUiState = RamCaptureUiState()
)

/**
 * ViewModel for module check functionality
 */
data class RamCaptureUiState(
    val available: Boolean = false,
    val running: Boolean = false,
    val busy: Boolean = false,
    val reason: String = "unknown",
    val admitted: Int = 0,
    val pending: Int = 0,
    val incomplete: Boolean = false,
    val error: String? = null
)

class ModuleCheckViewModel(
    private val moduleCheckRepository: ModuleCheckRepository
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(ModuleCheckUiState(isLoading = false))
    val uiState: StateFlow<ModuleCheckUiState> = _uiState.asStateFlow()
    fun reloadCode() {
        if (_uiState.value.reloading) return
        _uiState.update { it.copy(reloading = true, reloadReport = null) }
        viewModelScope.launch {
            try {
                val report = moduleCheckRepository.reloadCode()
                _uiState.update { it.copy(reloadReport = report) }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                _uiState.update { it.copy(reloadReport = com.js.nowakelock.data.config.CodeReloadReport(error = e.message)) }
            }
            finally { _uiState.update { it.copy(reloading = false) } }
        }
    }
    
    init {
        checkModuleStatus()
        refreshRam()
    }

    fun refreshRam() = ramCommand(ProviderMethod.RamStatus)
    fun startRam() = ramCommand(ProviderMethod.RamStart)
    fun stopRam() = ramCommand(ProviderMethod.RamStop)

    private fun ramCommand(method: ProviderMethod) {
        if (_uiState.value.ram.busy) return
        _uiState.update { it.copy(ram = it.ram.copy(busy = true, error = null)) }
        viewModelScope.launch {
            try {
                val result = UiStatisticsStore.getInstance(BasicApp.context).command(method)
                _uiState.update { it.copy(ram = RamCaptureUiState(
                    available = result.getBoolean("ramAvailable"),
                    running = result.getBoolean("recordingEnabled"),
                    reason = result.getString("recordCaptureReason") ?: "unknown",
                    admitted = result.getInt("recordCaptureAdmitted"),
                    pending = result.getInt("recordPending"),
                    incomplete = result.getBoolean("recordIncomplete")
                )) }
            } catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) {
                _uiState.update { it.copy(ram = RamCaptureUiState(error = e.message ?: "Runtime unavailable")) }
            }
        }
    }
    
    /**
     * Perform module check and update UI state
     */
    fun checkModuleStatus() {
        viewModelScope.launch {
            try {
                _uiState.update { it.copy(isLoading = true, error = null) }
                
                moduleCheckRepository.checkModuleStatus().collect { result ->
                    // First emission is empty result (loading state)
                    // Second emission is actual result
                    _uiState.update {
                        it.copy(isLoading = false, result = result)
                    }
                }
            } catch (e: Exception) {
                _uiState.update { 
                    it.copy(
                        isLoading = false, 
                        error = e.message ?: "Error checking module status"
                    )
                }
            }
        }
    }
    
    /**
     * Get text description for a check status
     */
    fun getStatusDescription(status: CheckStatus): String {
        return when (status) {
            CheckStatus.NORMAL -> "All module components are working properly"
            CheckStatus.WARNING -> "Module is active but some hooks are not working"
            CheckStatus.ERROR -> "Critical module components are not working"
        }
    }
}
