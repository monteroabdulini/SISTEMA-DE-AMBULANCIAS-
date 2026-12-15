package com.example.sistemadeambulancias.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sistemadeambulancias.data.AmbulanceEntity
import com.example.sistemadeambulancias.data.EmergencyEntity
import com.example.sistemadeambulancias.data.HospitalEntity
import com.example.sistemadeambulancias.data.SimulationLogEntity
import com.example.sistemadeambulancias.data.ZoneEntity
import com.example.sistemadeambulancias.ui.viewmodels.ManagementViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManagementScreen(viewModel: ManagementViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddEmergencyDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            if (selectedTab == 0) {
                FloatingActionButton(
                    onClick = { showAddEmergencyDialog = true },
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Reportar Emergencia")
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header Tabs
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("🚨 Emergencias (${uiState.emergencies.size})", fontSize = 11.sp) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("🚑 Flota (${uiState.ambulances.size})", fontSize = 11.sp) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("🏥 Hospitales (${uiState.hospitals.size})", fontSize = 11.sp) }
                )
                Tab(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    text = { Text("📊 Logs C++ (${uiState.logs.size})", fontSize = 11.sp) }
                )
            }

            // Tab Contents
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(12.dp)
            ) {
                when (selectedTab) {
                    0 -> EmergenciesList(uiState.emergencies, uiState.zones)
                    1 -> AmbulancesList(uiState.ambulances, uiState.zones, onUpdateStatus = { amb, stat -> viewModel.updateAmbulanceStatus(amb, stat) })
                    2 -> HospitalsList(uiState.hospitals, uiState.zones)
                    3 -> SimulationLogsList(uiState.logs, onClearLogs = { viewModel.clearSimulationLogs() })
                }
            }
        }

        // Add Emergency Dialog
        if (showAddEmergencyDialog) {
            AddEmergencyDialog(
                zones = uiState.zones,
                onDismiss = { showAddEmergencyDialog = false },
                onAdd = { name, desc, zoneId, urg ->
                    viewModel.addEmergency(name, desc, zoneId, urg)
                    showAddEmergencyDialog = false
                }
            )
        }
    }
}

@Composable
fun EmergenciesList(emergencies: List<EmergencyEntity>, zones: List<ZoneEntity>) {
    if (emergencies.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No hay emergencias registradas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(emergencies) { em ->
                val zoneName = zones.find { it.id == em.zoneId }?.name ?: "Zona ${em.zoneId}"
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = when (em.urgency) {
                            "ALTA" -> MaterialTheme.colorScheme.errorContainer
                            "MEDIA" -> MaterialTheme.colorScheme.secondaryContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(em.patientName, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            SuggestionChip(
                                onClick = {},
                                label = { Text(em.status, fontSize = 11.sp) }
                            )
                        }
                        Text(em.description, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("📍 $zoneName", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Text("Urgencia: ${em.urgency}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AmbulancesList(
    ambulances: List<AmbulanceEntity>,
    zones: List<ZoneEntity>,
    onUpdateStatus: (AmbulanceEntity, String) -> Unit
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(ambulances) { amb ->
            val zoneName = zones.find { it.id == amb.currentZoneId }?.name ?: "Zona ${amb.currentZoneId}"
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🚑 ${amb.code}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(Modifier.width(8.dp))
                            SuggestionChip(
                                onClick = {},
                                label = { Text(amb.type, fontSize = 10.sp) }
                            )
                        }
                        Text("Conductor: ${amb.driverName}", fontSize = 12.sp)
                        Text("📍 Ubicación actual: $zoneName", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        FilterChip(
                            selected = amb.status == "DISPONIBLE",
                            onClick = {
                                val next = if (amb.status == "DISPONIBLE") "MANTENIMIENTO" else "DISPONIBLE"
                                onUpdateStatus(amb, next)
                            },
                            label = { Text(amb.status, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun HospitalsList(hospitals: List<HospitalEntity>, zones: List<ZoneEntity>) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(hospitals) { hosp ->
            val zoneName = zones.find { it.id == hosp.zoneId }?.name ?: "Zona ${hosp.zoneId}"
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("🏥 ${hosp.name}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("📞 ${hosp.phone}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("📍 Ubicación: $zoneName", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { (hosp.totalBeds - hosp.availableBeds).toFloat() / hosp.totalBeds.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.primaryContainer
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Camas Libres: ${hosp.availableBeds}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text("Total: ${hosp.totalBeds}", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SimulationLogsList(logs: List<SimulationLogEntity>, onClearLogs: () -> Unit) {
    val dateFormat = remember { SimpleDateFormat("HH:mm:ss - dd/MM/yyyy", Locale.getDefault()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Historial de Algoritmos C++ (Room DB)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            IconButton(onClick = onClearLogs) {
                Icon(Icons.Default.DeleteSweep, contentDescription = "Limpiar Logs")
            }
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(logs) { log ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("⚡ ${log.algorithmName}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                            Text("${log.executionTimeMs} ms", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color(0xFF4CAF50))
                        }
                        Text("Entrada: ${log.inputsSummary}", fontSize = 11.sp)
                        Text("Resultado: ${log.resultSummary}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text("Hora: ${dateFormat.format(Date(log.timestamp))}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun AddEmergencyDialog(
    zones: List<ZoneEntity>,
    onDismiss: () -> Unit,
    onAdd: (String, String, Int, String) -> Unit
) {
    var patientName by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedZoneId by remember { mutableIntStateOf(zones.firstOrNull()?.id ?: 0) }
    var selectedUrgency by remember { mutableStateOf("ALTA") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reportar Nueva Emergencia") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = patientName,
                    onValueChange = { patientName = it },
                    label = { Text("Nombre del Paciente / Reportante") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Descripción del Caso") },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Zona de La Paz:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    items(zones) { z ->
                        FilterChip(
                            selected = selectedZoneId == z.id,
                            onClick = { selectedZoneId = z.id },
                            label = { Text(z.name, fontSize = 11.sp) }
                        )
                    }
                }
                Text("Nivel de Urgencia:", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALTA", "MEDIA", "BAJA").forEach { urg ->
                        FilterChip(
                            selected = selectedUrgency == urg,
                            onClick = { selectedUrgency = urg },
                            label = { Text(urg, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (patientName.isNotBlank() && description.isNotBlank()) {
                        onAdd(patientName, description, selectedZoneId, selectedUrgency)
                    }
                }
            ) {
                Text("Guardar Emergencia")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
