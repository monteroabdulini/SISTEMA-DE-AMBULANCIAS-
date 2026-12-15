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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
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
import com.example.sistemadeambulancias.data.RoadEntity
import com.example.sistemadeambulancias.data.ZoneEntity
import com.example.sistemadeambulancias.ui.viewmodels.UnionFindViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnionFindScreen(viewModel: UnionFindViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val currentStep = viewModel.getCurrentStep()
    val totalSteps = uiState.result?.steps?.size ?: 0

    // Component color palette
    val componentColors = listOf(
        Color(0xFF2196F3), // Blue
        Color(0xFF4CAF50), // Green
        Color(0xFFFF9800), // Orange
        Color(0xFF9C27B0), // Purple
        Color(0xFFE91E63), // Pink
        Color(0xFF00BCD4), // Cyan
        Color(0xFFFFEB3B), // Yellow
        Color(0xFF795548), // Brown
        Color(0xFF607D8B)  // Blue Grey
    )

    fun getComponentColor(zoneId: Int): Color {
        val parents = uiState.result?.parents ?: return Color.Gray
        if (zoneId !in parents.indices) return Color.Gray
        
        // Find root
        var curr = zoneId
        while (curr in parents.indices && curr != parents[curr]) {
            curr = parents[curr]
        }
        return componentColors[curr % componentColors.size]
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header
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
                            Icon(Icons.Default.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Union-Find (DSU) - Conectividad de Zonas", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                "Componentes: ${uiState.result?.numComponents ?: 0}",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Text(
                        "Identifica zonas conectadas por vías disponibles y detecta sectores aislados.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            // Interactive DSU Graph Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF1B2232))
            ) {
                val density = LocalDensity.current.density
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

                            val isStepRoad = currentStep != null && (
                                (currentStep.u == road.sourceZoneId && currentStep.v == road.targetZoneId) ||
                                (currentStep.u == road.targetZoneId && currentStep.v == road.sourceZoneId)
                            )

                            val color = when {
                                isStepRoad -> Color(0xFFFFD700)
                                !road.isAvailable -> Color(0xFFE53935)
                                else -> Color(0xFF81C784)
                            }

                            drawLine(
                                color = color,
                                start = start,
                                end = end,
                                strokeWidth = if (isStepRoad) 8f else 4f,
                                pathEffect = if (!road.isAvailable) PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f) else null
                            )
                        }
                    }

                    // 2. Draw Zone Nodes
                    for (zone in uiState.zones) {
                        val offset = getZoneOffset(zone.id)
                        val zoneColor = getComponentColor(zone.id)
                        val isHighlighted = currentStep != null && (
                            currentStep.u == zone.id || currentStep.v == zone.id ||
                            currentStep.node == zone.id || currentStep.child == zone.id ||
                            currentStep.parent == zone.id
                        )

                        Box(
                            modifier = Modifier
                                .offset(
                                    x = (offset.x / density - 30).dp,
                                    y = (offset.y / density - 30).dp
                                )
                                .size(60.dp)
                                .clickable {
                                    // Toggle zone query
                                    viewModel.setQueryZones(zone.id, uiState.targetZoneQuery)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .background(zoneColor, CircleShape)
                                        .border(
                                            width = if (isHighlighted) 3.dp else 1.dp,
                                            color = if (isHighlighted) Color.Yellow else Color.White,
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

            // Step Log Card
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
                        listOf(1500L to "0.5x", 1000L to "1x", 500L to "2x").forEach { (speedMs, label) ->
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

            // Road Toggle Selector (Simulate Blocked / Unblocked roads)
            Surface(
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Simular Habilitación de Vías La Paz (Actualiza DSU):", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        items(uiState.roads) { road ->
                            FilterChip(
                                selected = road.isAvailable,
                                onClick = { viewModel.toggleRoadAvailability(road) },
                                label = { Text("${road.roadName} (${if (road.isAvailable) "Abierta" else "Bloqueada"})", fontSize = 11.sp) },
                                leadingIcon = {
                                    Icon(
                                        if (road.isAvailable) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                        contentDescription = null,
                                        tint = if (road.isAvailable) Color(0xFF4CAF50) else Color(0xFFE53935)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
