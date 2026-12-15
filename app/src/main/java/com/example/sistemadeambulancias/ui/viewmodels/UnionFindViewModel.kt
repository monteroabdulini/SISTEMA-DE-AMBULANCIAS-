package com.example.sistemadeambulancias.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sistemadeambulancias.data.RoadEntity
import com.example.sistemadeambulancias.data.ZoneEntity
import com.example.sistemadeambulancias.native.UnionFindResult
import com.example.sistemadeambulancias.native.UnionFindStep
import com.example.sistemadeambulancias.repository.AmbulanceRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class UnionFindUiState(
    val zones: List<ZoneEntity> = emptyList(),
    val roads: List<RoadEntity> = emptyList(),
    val result: UnionFindResult? = null,
    val currentStepIndex: Int = 0,
    val isPlaying: Boolean = false,
    val playbackSpeedMs: Long = 1000L,
    val sourceZoneQuery: Int = 0,
    val targetZoneQuery: Int = 4,
    val isConnectedQuery: Boolean? = null
)

class UnionFindViewModel(private val repository: AmbulanceRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(UnionFindUiState())
    val uiState: StateFlow<UnionFindUiState> = _uiState.asStateFlow()

    private var autoPlayJob: Job? = null

    init {
        viewModelScope.launch {
            combine(repository.zones, repository.roads) { z, r ->
                _uiState.update { it.copy(zones = z, roads = r) }
                runAlgorithm()
            }.collect()
        }
    }

    fun runAlgorithm() {
        viewModelScope.launch {
            pausePlayback()
            val res = repository.runUnionFind()
            _uiState.update { it.copy(result = res, currentStepIndex = 0) }
            checkConnectionQuery()
        }
    }

    fun toggleRoadAvailability(road: RoadEntity) {
        viewModelScope.launch {
            repository.setRoadAvailability(road.id, !road.isAvailable)
            runAlgorithm()
        }
    }

    fun setQueryZones(source: Int, target: Int) {
        _uiState.update { it.copy(sourceZoneQuery = source, targetZoneQuery = target) }
        checkConnectionQuery()
    }

    private fun checkConnectionQuery() {
        val res = _uiState.value.result ?: return
        val src = _uiState.value.sourceZoneQuery
        val tgt = _uiState.value.targetZoneQuery
        if (src in res.parents.indices && tgt in res.parents.indices) {
            // Find root in result parents
            fun findRoot(x: Int): Int {
                var c = x
                while (c != res.parents[c]) c = res.parents[c]
                return c
            }
            val isConnected = findRoot(src) == findRoot(tgt)
            _uiState.update { it.copy(isConnectedQuery = isConnected) }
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

    fun getCurrentStep(): UnionFindStep? {
        val steps = _uiState.value.result?.steps ?: return null
        val idx = _uiState.value.currentStepIndex
        return if (idx in steps.indices) steps[idx] else null
    }
}
