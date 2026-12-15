package com.example.sistemadeambulancias.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sistemadeambulancias.data.*
import com.example.sistemadeambulancias.native.DijkstraResultKotlin
import com.example.sistemadeambulancias.repository.AmbulanceRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class MapUiState(
    val zones: List<ZoneEntity> = emptyList(),
    val roads: List<RoadEntity> = emptyList(),
    val hospitals: List<HospitalEntity> = emptyList(),
    val ambulances: List<AmbulanceEntity> = emptyList(),
    val emergencies: List<EmergencyEntity> = emptyList(),
    val selectedZone: ZoneEntity? = null,
    val selectedDijkstraResult: DijkstraResultKotlin? = null,
    val isDispatching: Boolean = false,
    val statusMessage: String? = null
)

class MapViewModel(private val repository: AmbulanceRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.zones,
                repository.roads,
                repository.hospitals,
                repository.ambulances,
                repository.emergencies
            ) { z, r, h, a, e ->
                MapUiState(
                    zones = z,
                    roads = r,
                    hospitals = h,
                    ambulances = a,
                    emergencies = e
                )
            }.collect { state ->
                _uiState.update { prev ->
                    state.copy(
                        selectedZone = prev.selectedZone,
                        selectedDijkstraResult = prev.selectedDijkstraResult,
                        isDispatching = prev.isDispatching,
                        statusMessage = prev.statusMessage
                    )
                }
            }
        }
    }

    fun selectZone(zone: ZoneEntity?) {
        _uiState.update { it.copy(selectedZone = zone) }
    }

    fun toggleRoadAvailability(road: RoadEntity) {
        viewModelScope.launch {
            repository.setRoadAvailability(road.id, !road.isAvailable)
            val action = if (!road.isAvailable) "HABILITADA" else "BLOQUEADA"
            _uiState.update { it.copy(statusMessage = "Vía '${road.roadName}' $action") }
        }
    }

    fun dispatchNearestAmbulance(emergency: EmergencyEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isDispatching = true, statusMessage = "Buscando ambulancia disponible para la emergencia...") }
            
            val availableAmbulances = _uiState.value.ambulances.filter { it.status == "DISPONIBLE" }
            if (availableAmbulances.isEmpty()) {
                _uiState.update { it.copy(isDispatching = false, statusMessage = "⚠️ No hay ambulancias disponibles actualmente") }
                return@launch
            }

            var bestAmbulance: AmbulanceEntity? = null
            var bestResult: DijkstraResultKotlin? = null
            var minTime = Int.MAX_VALUE

            for (amb in availableAmbulances) {
                val res = repository.runDijkstra(amb.currentZoneId, emergency.zoneId)
                if (res.totalTime >= 0 && res.totalTime < minTime) {
                    minTime = res.totalTime
                    bestAmbulance = amb
                    bestResult = res
                }
            }

            if (bestAmbulance != null && bestResult != null) {
                // Update ambulance & emergency status
                repository.updateAmbulance(bestAmbulance.copy(status = "EN_CAMINO", currentZoneId = emergency.zoneId))
                repository.updateEmergency(emergency.copy(status = "EN_ATENCION", assignedAmbulanceId = bestAmbulance.id, responseTimeMinutes = minTime))

                _uiState.update {
                    it.copy(
                        isDispatching = false,
                        selectedDijkstraResult = bestResult,
                        statusMessage = "🚑 Ambulancia ${bestAmbulance.code} asignada. Tiempo de llegada: $minTime min"
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        isDispatching = false,
                        statusMessage = "❌ No hay rutas disponibles para alcanzar la Zona de la emergencia"
                    )
                }
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }
}
