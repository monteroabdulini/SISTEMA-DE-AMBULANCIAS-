package com.example.sistemadeambulancias.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sistemadeambulancias.native.BinarySearchResultKotlin
import com.example.sistemadeambulancias.native.BinarySearchStep
import com.example.sistemadeambulancias.repository.AmbulanceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class BinarySearchUiState(
    val requiredEmergencies: Int = 2,
    val result: BinarySearchResultKotlin? = null,
    val currentStepIndex: Int = 0,
    val isPlaying: Boolean = false,
    val playbackSpeedMs: Long = 1200L
)

class BinarySearchViewModel(private val repository: AmbulanceRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(BinarySearchUiState())
    val uiState: StateFlow<BinarySearchUiState> = _uiState.asStateFlow()

    private var autoPlayJob: Job? = null

    init {
        runAlgorithm()
    }

    fun setRequiredEmergencies(count: Int) {
        if (count > 0) {
            _uiState.update { it.copy(requiredEmergencies = count) }
            runAlgorithm()
        }
    }

    fun runAlgorithm() {
        viewModelScope.launch {
            pausePlayback()
            val req = _uiState.value.requiredEmergencies
            val res = repository.runBinarySearchOnAnswer(req)
            _uiState.update { it.copy(result = res, currentStepIndex = 0) }
        }
    }

    fun stepForward() {
        val totalSteps = _uiState.value.result?.steps?.size ?: 0
        if (_uiState.value.currentStepIndex < totalSteps - 1) {
            _uiState.update { it.copy(currentStepIndex = it.currentStepIndex + 1) }
        } else {
            pausePlayback()
        }
    }

    fun stepBackward() {
        if (_uiState.value.currentStepIndex > 0) {
            _uiState.update { it.copy(currentStepIndex = it.currentStepIndex - 1) }
        }
    }

    fun jumpToStep(index: Int) {
        val totalSteps = _uiState.value.result?.steps?.size ?: 0
        if (index in 0 until totalSteps) {
            _uiState.update { it.copy(currentStepIndex = index) }
        }
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) {
            pausePlayback()
        } else {
            startPlayback()
        }
    }

    private fun startPlayback() {
        _uiState.update { it.copy(isPlaying = true) }
        autoPlayJob?.cancel()
        autoPlayJob = viewModelScope.launch {
            while (_uiState.value.isPlaying) {
                delay(_uiState.value.playbackSpeedMs)
                val totalSteps = _uiState.value.result?.steps?.size ?: 0
                if (_uiState.value.currentStepIndex < totalSteps - 1) {
                    _uiState.update { it.copy(currentStepIndex = it.currentStepIndex + 1) }
                } else {
                    pausePlayback()
                    break
                }
            }
        }
    }

    private fun pausePlayback() {
        autoPlayJob?.cancel()
        _uiState.update { it.copy(isPlaying = false) }
    }

    fun setPlaybackSpeed(speedMs: Long) {
        _uiState.update { it.copy(playbackSpeedMs = speedMs) }
        if (_uiState.value.isPlaying) {
            startPlayback()
        }
    }

    fun getCurrentStep(): BinarySearchStep? {
        val steps = _uiState.value.result?.steps ?: return null
        val idx = _uiState.value.currentStepIndex
        return if (idx in steps.indices) steps[idx] else null
    }
}
