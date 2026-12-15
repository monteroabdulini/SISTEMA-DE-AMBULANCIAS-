package com.example.sistemadeambulancias.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.sistemadeambulancias.data.*
import com.example.sistemadeambulancias.repository.AmbulanceRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class ManagementUiState(
    val hospitals: List<HospitalEntity> = emptyList(),
    val ambulances: List<AmbulanceEntity> = emptyList(),
    val emergencies: List<EmergencyEntity> = emptyList(),
    val zones: List<ZoneEntity> = emptyList(),
    val logs: List<SimulationLogEntity> = emptyList()
)

class ManagementViewModel(private val repository: AmbulanceRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ManagementUiState())
    val uiState: StateFlow<ManagementUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                repository.hospitals,
                repository.ambulances,
                repository.emergencies,
                repository.zones,
                repository.simulationLogs
            ) { h, a, e, z, l ->
                ManagementUiState(hospitals = h, ambulances = a, emergencies = e, zones = z, logs = l)
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun addEmergency(patientName: String, description: String, zoneId: Int, urgency: String) {
        viewModelScope.launch {
            val emergency = EmergencyEntity(
                patientName = patientName,
                description = description,
                zoneId = zoneId,
                urgency = urgency,
                status = "PENDIENTE"
            )
            repository.insertEmergency(emergency)
        }
    }

    fun updateAmbulanceStatus(ambulance: AmbulanceEntity, newStatus: String) {
        viewModelScope.launch {
            repository.updateAmbulance(ambulance.copy(status = newStatus))
        }
    }

    fun clearSimulationLogs() {
        viewModelScope.launch {
            repository.clearLogs()
        }
    }
}
