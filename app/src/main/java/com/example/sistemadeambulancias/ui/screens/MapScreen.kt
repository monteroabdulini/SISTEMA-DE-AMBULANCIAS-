package com.example.sistemadeambulancias.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sistemadeambulancias.data.*
import com.example.sistemadeambulancias.ui.viewmodels.MapUiState
import com.example.sistemadeambulancias.ui.viewmodels.MapViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(viewModel: MapViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    var showAddEmergencyDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.statusMessage) {
        uiState.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddEmergencyDialog = true },
                icon = { Icon(Icons.Default.AddAlert, contentDescription = "Nueva Emergencia") },
                text = { Text("Reportar Emergencia") },
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = Color.White
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header Info Bar
            Surface(
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Map, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            "Red Vial La Paz",
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {},
                            label = { Text("🏥 ${uiState.hospitals.size} Hosp") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {},
                            label = { Text("🚑 ${uiState.ambulances.count { it.status == "DISPONIBLE" }} Disp") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {},
                            label = { Text("🚨 ${uiState.emergencies.count { it.status == "PENDIENTE" }} Emerg") }
                        )
                    }
                }
            }

            // Interactive Map Canvas Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF1E2638))
            ) {
                LaPazInteractiveMap(
                    zones = uiState.zones,
                    roads = uiState.roads,
                    hospitals = uiState.hospitals,
                    ambulances = uiState.ambulances,
                    emergencies = uiState.emergencies,
                    selectedZone = uiState.selectedZone,
                    dijkstraPath = uiState.selectedDijkstraResult?.path ?: emptyList(),
                    onZoneClick = { viewModel.selectZone(it) },
                    onRoadClick = { viewModel.toggleRoadAvailability(it) }
                )

                // Legend Overlay
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.75f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        Text("Leyenda Mapa La Paz", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                            Box(modifier = Modifier.size(10.dp).background(Color(0xFF4CAF50), CircleShape))
                            Spacer(Modifier.width(6.dp))
                            Text("Vía Habilitada", color = Color.LightGray, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                            Box(modifier = Modifier.size(10.dp).background(Color(0xFFF44336), CircleShape))
                            Spacer(Modifier.width(6.dp))
                            Text("Vía Bloqueada", color = Color.LightGray, fontSize = 10.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)) {
                            Box(modifier = Modifier.size(10.dp).background(Color(0xFFFFD700), CircleShape))
                            Spacer(Modifier.width(6.dp))
                            Text("Ruta Dijkstra Óptima", color = Color.LightGray, fontSize = 10.sp)
                        }
                    }
                }
            }

            // Bottom Panel: Selected Zone Info & Emergencies Quick Dispatch
            val selectedZone = uiState.selectedZone
            if (selectedZone != null) {
                Card(
                    shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    selectedZone.name,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp
                                )
                                Text(
                                    selectedZone.description,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.selectZone(null) }) {
                                Icon(Icons.Default.Close, contentDescription = "Cerrar")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        val zoneHospitals = uiState.hospitals.filter { it.zoneId == selectedZone.id }
                        val zoneAmbulances = uiState.ambulances.filter { it.currentZoneId == selectedZone.id }
                        val zoneEmergencies = uiState.emergencies.filter { it.zoneId == selectedZone.id && it.status == "PENDIENTE" }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            Text("🏥 Hospitales: ${zoneHospitals.size}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("🚑 Ambulancias: ${zoneAmbulances.size}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("🚨 Emergencias: ${zoneEmergencies.size}", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        }

                        if (zoneEmergencies.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Emergencias Pendientes en esta Zona:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                items(zoneEmergencies) { em ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(em.patientName, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                Text(em.description, fontSize = 10.sp)
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Button(
                                                onClick = { viewModel.dispatchNearestAmbulance(em) },
                                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                enabled = !uiState.isDispatching
                                            ) {
                                                Text("Despachar C++", fontSize = 11.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Pending Emergencies Strip
                val pendingEmergencies = uiState.emergencies.filter { it.status == "PENDIENTE" }
                if (pendingEmergencies.isNotEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                "🚨 Emergencias Activas - Despacho Automático Dijkstra (C++)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(top = 6.dp)
                            ) {
                                items(pendingEmergencies) { em ->
                                    val zoneName = uiState.zones.find { it.id == em.zoneId }?.name ?: "Zona ${em.zoneId}"
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(em.patientName, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                                Text("$zoneName • ${em.urgency}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onErrorContainer)
                                            }
                                            Spacer(Modifier.width(12.dp))
                                            Button(
                                                onClick = { viewModel.dispatchNearestAmbulance(em) },
                                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                                enabled = !uiState.isDispatching
                                            ) {
                                                Text("Despachar 🚑", fontSize = 11.sp, color = Color.White)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LaPazInteractiveMap(
    zones: List<ZoneEntity>,
    roads: List<RoadEntity>,
    hospitals: List<HospitalEntity>,
    ambulances: List<AmbulanceEntity>,
    emergencies: List<EmergencyEntity>,
    selectedZone: ZoneEntity?,
    dijkstraPath: List<Int>,
    onZoneClick: (ZoneEntity) -> Unit,
    onRoadClick: (RoadEntity) -> Unit
) {
    val density = LocalDensity.current.density
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()

        // Helper to get Offset from Zone ratios
        fun getZoneOffset(zoneId: Int): Offset {
            val z = zones.find { it.id == zoneId } ?: return Offset(widthPx / 2, heightPx / 2)
            return Offset(z.xRatio * widthPx, z.yRatio * heightPx)
        }

        // Draw Roads Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            // 1. Draw Road Edges
            for (road in roads) {
                val start = getZoneOffset(road.sourceZoneId)
                val end = getZoneOffset(road.targetZoneId)

                val isDijkstraEdge = dijkstraPath.size >= 2 && dijkstraPath.zipWithNext().any { (a, b) ->
                    (a == road.sourceZoneId && b == road.targetZoneId) || (b == road.sourceZoneId && a == road.targetZoneId)
                }

                val lineColor = when {
                    isDijkstraEdge -> Color(0xFFFFD700) // Gold for shortest path
                    !road.isAvailable -> Color(0xFFE53935) // Red for blocked
                    else -> Color(0xFF4CAF50) // Green for open
                }

                val strokeWidth = if (isDijkstraEdge) 10f else 5f

                drawLine(
                    color = lineColor,
                    start = start,
                    end = end,
                    strokeWidth = strokeWidth,
                    pathEffect = if (!road.isAvailable) PathEffect.dashPathEffect(floatArrayOf(15f, 15f), 0f) else null
                )
            }
        }

        // 2. Zone Nodes & Icons Overlay
        for (zone in zones) {
            val offset = getZoneOffset(zone.id)
            val isSelected = selectedZone?.id == zone.id
            val isInDijkstraPath = dijkstraPath.contains(zone.id)

            val zoneHospitals = hospitals.filter { it.zoneId == zone.id }
            val zoneAmbulances = ambulances.filter { it.currentZoneId == zone.id }
            val zoneEmergencies = emergencies.filter { it.zoneId == zone.id && it.status == "PENDIENTE" }

            Box(
                modifier = Modifier
                    .offset(
                        x = (offset.x / density - 40).dp,
                        y = (offset.y / density - 40).dp
                    )
                    .size(80.dp)
                    .clickable { onZoneClick(zone) },
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Node Badge Circle
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                color = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isInDijkstraPath -> Color(0xFFFFD700)
                                    zoneEmergencies.isNotEmpty() -> Color(0xFFE53935)
                                    else -> Color(0xFF2B3A55)
                                },
                                shape = CircleShape
                            )
                            .border(
                                width = if (isSelected || isInDijkstraPath) 3.dp else 1.dp,
                                color = Color.White,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${zone.id}",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    // Zone Name Label
                    Text(
                        zone.name,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )

                    // Icons Badges Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        if (zoneHospitals.isNotEmpty()) {
                            Text("🏥", fontSize = 10.sp)
                        }
                        if (zoneAmbulances.isNotEmpty()) {
                            Text("🚑${zoneAmbulances.size}", fontSize = 10.sp, color = Color.Yellow)
                        }
                        if (zoneEmergencies.isNotEmpty()) {
                            Text("🚨", fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}
