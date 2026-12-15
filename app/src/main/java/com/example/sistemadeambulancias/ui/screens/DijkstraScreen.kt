package com.example.sistemadeambulancias.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sistemadeambulancias.ui.viewmodels.DijkstraViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DijkstraScreen(viewModel: DijkstraViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val currentStep = viewModel.getCurrentStep()
    val totalSteps = uiState.result?.steps?.size ?: 0
    val path = uiState.result?.path ?: emptyList()

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header Bar & Zone Selectors
            Surface(
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AltRoute, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Dijkstra - Ruta Óptima Ambulancia", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }

                        if (uiState.result != null && uiState.result!!.totalTime >= 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF4CAF50)
                            ) {
                                Text(
                                    "Tiempo: ${uiState.result!!.totalTime} min",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    // Source & Target Dropdowns / Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Origen (Ambulancia):", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(uiState.zones) { z ->
                                    FilterChip(
                                        selected = uiState.sourceZoneId == z.id,
                                        onClick = { viewModel.setSourceAndTarget(z.id, uiState.targetZoneId) },
                                        label = { Text("Z${z.id}", fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("Destino (Emergencia/Hospital):", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                items(uiState.zones) { z ->
                                    FilterChip(
                                        selected = uiState.targetZoneId == z.id,
                                        onClick = { viewModel.setSourceAndTarget(uiState.sourceZoneId, z.id) },
                                        label = { Text("Z${z.id}", fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Interactive Dijkstra Map Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF1B2232))
            ) {
                val density = LocalDensity.current.density
                val path = uiState.result?.path ?: emptyList()

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val widthPx = constraints.maxWidth.toFloat()
                    val heightPx = constraints.maxHeight.toFloat()

                    fun getZoneOffset(zoneId: Int): Offset {
                        val z = uiState.zones.find { it.id == zoneId } ?: return Offset(widthPx / 2, heightPx / 2)
                        return Offset(z.xRatio * widthPx, z.yRatio * heightPx)
                    }

                    // 1. Draw Roads
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        for (road in uiState.roads) {
                            val start = getZoneOffset(road.sourceZoneId)
                            val end = getZoneOffset(road.targetZoneId)

                            val isPathEdge = path.size >= 2 && path.zipWithNext().any { (a, b) ->
                                (a == road.sourceZoneId && b == road.targetZoneId) || (b == road.sourceZoneId && a == road.targetZoneId)
                            }

                            val isExaminingEdge = currentStep != null && (
                                (currentStep.from == road.sourceZoneId && currentStep.to == road.targetZoneId) ||
                                (currentStep.from == road.targetZoneId && currentStep.to == road.sourceZoneId)
                            )

                            val lineColor = when {
                                isExaminingEdge -> Color(0xFFFFD700) // Examining
                                isPathEdge -> Color(0xFF4CAF50) // Final shortest path
                                !road.isAvailable -> Color(0xFFE53935)
                                else -> Color(0xFF5C6BC0)
                            }

                            drawLine(
                                color = lineColor,
                                start = start,
                                end = end,
                                strokeWidth = if (isExaminingEdge || isPathEdge) 8f else 3f,
                                pathEffect = if (!road.isAvailable) PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f) else null
                            )
                        }
                    }

                    // 2. Draw Zone Nodes
                    for (zone in uiState.zones) {
                        val offset = getZoneOffset(zone.id)
                        val isSource = zone.id == uiState.sourceZoneId
                        val isTarget = zone.id == uiState.targetZoneId
                        val isInPath = path.contains(zone.id)
                        val isVisited = currentStep != null && currentStep.node == zone.id

                        val nodeColor = when {
                            isSource -> Color(0xFF2196F3)
                            isTarget -> Color(0xFFE53935)
                            isVisited -> Color(0xFFFFD700)
                            isInPath -> Color(0xFF4CAF50)
                            else -> Color(0xFF37474F)
                        }

                        Box(
                            modifier = Modifier
                                .offset(
                                    x = (offset.x / density - 30).dp,
                                    y = (offset.y / density - 30).dp
                                )
                                .size(60.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(nodeColor, CircleShape)
                                        .border(
                                            width = if (isSource || isTarget || isVisited) 3.dp else 1.dp,
                                            color = Color.White,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "${zone.id}",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                }
                                Text(
                                    zone.name,
                                    color = Color.White,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.background(Color.Black.copy(0.6f), RoundedCornerShape(2.dp))
                                )
                            }
                        }
                    }
                }
            }

            // Step Log Card & Control Panel
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Paso ${uiState.currentStepIndex + 1} de $totalSteps",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        AssistChip(
                            onClick = { viewModel.runAlgorithm() },
                            label = { Text("Reejecutar C++") },
                            leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }

                    if (currentStep != null) {
                        Text(
                            currentStep.description,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    // Path Result String
                    if (path.isNotEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Text("Ruta Encontrada: ", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text(
                                path.joinToString(" ➔ ") { "Zona $it" },
                                color = Color(0xFF4CAF50),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }

                    // Playback Controls Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.stepBackward() }, enabled = uiState.currentStepIndex > 0) {
                            Icon(Icons.Default.SkipPrevious, contentDescription = "Anterior")
                        }
                        IconButton(
                            onClick = { viewModel.togglePlayPause() },
                            colors = IconButtonDefaults.filledIconButtonColors()
                        ) {
                            Icon(
                                if (uiState.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = "Play/Pause"
                            )
                        }
                        IconButton(
                            onClick = { viewModel.stepForward() },
                            enabled = uiState.currentStepIndex < totalSteps - 1
                        ) {
                            Icon(Icons.Default.SkipNext, contentDescription = "Siguiente")
                        }

                        Spacer(Modifier.width(16.dp))
                        Text("Velocidad:", fontSize = 11.sp)
                        Spacer(Modifier.width(4.dp))
                        listOf(1500L to "0.5x", 800L to "1x", 400L to "2x").forEach { (speedMs, label) ->
                            FilterChip(
                                selected = uiState.playbackSpeedMs == speedMs,
                                onClick = { viewModel.setPlaybackSpeed(speedMs) },
                                label = { Text(label, fontSize = 10.sp) },
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
