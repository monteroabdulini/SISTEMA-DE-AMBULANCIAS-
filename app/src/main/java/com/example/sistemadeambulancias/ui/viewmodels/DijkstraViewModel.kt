package com.example.sistemadeambulancias.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sistemadeambulancias.data.RoadEntity
import com.example.sistemadeambulancias.data.ZoneEntity
import com.example.sistemadeambulancias.native.DijkstraResultKotlin
import com.example.sistemadeambulancias.native.DijkstraStep
import com.example.sistemadeambulancias.repository.AmbulanceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class DijkstraUiState(
    val zones: List<ZoneEntity> = emptyList(),
    val roads: List<RoadEntity> = emptyList(),
    val sourceZoneId: Int = 2, // Centro
    val targetZoneId: Int = 4, // Miraflores
    val result: DijkstraResultKotlin? = null,
    val currentStepIndex: Int = 0,
    val isPlaying: Boolean = false,
    val playbackSpeedMs: Long = 800L
)

class DijkstraViewModel(private val repository: AmbulanceRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(DijkstraUiState())
    val uiState: StateFlow<DijkstraUiState> = _uiState.asStateFlow()

    private var autoPlayJob: Job? = null

    init {
        viewModelScope.launch {
            combine(repository.zones, repository.roads) { z, r ->
                _uiState.update { it.copy(zones = z, roads = r) }
                runAlgorithm()
            }.collect()
        }
    }

    fun setSourceAndTarget(sourceId: Int, targetId: Int) {
        _uiState.update { it.copy(sourceZoneId = sourceId, targetZoneId = targetId) }
        runAlgorithm()
    }

    fun runAlgorithm() {
        viewModelScope.launch {
            pausePlayback()
            val state = _uiState.value
            val res = repository.runDijkstra(state.sourceZoneId, state.targetZoneId)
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

    fun getCurrentStep(): DijkstraStep? {
        val steps = _uiState.value.result?.steps ?: return null
        val idx = _uiState.value.currentStepIndex
        return if (idx in steps.indices) steps[idx] else null
    }
}
