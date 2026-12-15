package com.example.sistemadeambulancias.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sistemadeambulancias.ui.viewmodels.BinarySearchViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BinarySearchScreen(viewModel: BinarySearchViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val currentStep = viewModel.getCurrentStep()
    val totalSteps = uiState.result?.steps?.size ?: 0

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header Bar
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
                            Icon(Icons.Default.HourglassTop, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Búsqueda Binaria en la Respuesta", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }

                        if (uiState.result != null && uiState.result!!.optimalTime >= 0) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0xFF4CAF50)
                            ) {
                                Text(
                                    "Menor Tiempo Máx: ${uiState.result!!.optimalTime} min",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    Text(
                        "Optimiza el menor tiempo máximo de respuesta para atender 'K' emergencias simultáneas.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp)
                    )

                    Spacer(Modifier.height(8.dp))

                    // Selector for Required Emergencies
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Emergencias a Atender (K):", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        listOf(1, 2, 3, 4, 5).forEach { k ->
                            FilterChip(
                                selected = uiState.requiredEmergencies == k,
                                onClick = { viewModel.setRequiredEmergencies(k) },
                                label = { Text("$k", fontSize = 11.sp) }
                            )
                        }
                    }
                }
            }

            // Visualizer Area
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .background(Color(0xFF1B2232))
                    .padding(16.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (currentStep != null) {
                    // Search Interval [Low, High] Card
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF2B3A55)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("Rango de Búsqueda Binaria [Low, High]", color = Color.LightGray, fontSize = 12.sp)

                            Spacer(Modifier.height(12.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceAround,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Low
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("LOW", fontSize = 10.sp, color = Color.Gray)
                                    Text("${currentStep.low ?: 0} min", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Cyan)
                                }

                                // Mid Marker
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = when (currentStep.feasible) {
                                        true -> Color(0xFF4CAF50)
                                        false -> Color(0xFFE53935)
                                        else -> Color(0xFFFFD700)
                                    }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("MID (Prueba)", fontSize = 10.sp, color = Color.White)
                                        Text(
                                            "${currentStep.mid ?: "-"} min",
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                        if (currentStep.feasible != null) {
                                            Text(
                                                if (currentStep.feasible) "SÍ Factible ✅" else "NO Factible ❌",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                                // High
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("HIGH", fontSize = 10.sp, color = Color.Gray)
                                    Text("${currentStep.high ?: 0} min", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Magenta)
                                }
                            }

                            Spacer(Modifier.height(16.dp))

                            // Action Rule Explanation
                            val explanation = when (currentStep.action) {
                                "INIT" -> "Paso 1: Se establece el rango inicial de búsqueda $[0, 120] min."
                                "EVALUATE_MID" -> "Probando si con un tiempo máximo de ${currentStep.mid} min es posible atender ${uiState.requiredEmergencies} emergencias..."
                                "NEW_BEST" -> "✅ ¡Factible! Guardamos ${currentStep.optimalTime} min como mejor tiempo y reducimos High = ${currentStep.high} min para buscar uno menor."
                                "INCREASE_TIME" -> "❌ ¡No alcanza! ${currentStep.mid} min es insuficiente. Incrementamos Low = ${currentStep.low} min."
                                "FINISHED" -> "🎉 ¡Búsqueda completada! El menor tiempo máximo de atención es ${currentStep.optimalTime} minutos."
                                else -> currentStep.action
                            }

                            Surface(
                                color = Color.Black.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    explanation,
                                    color = Color.White,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(12.dp)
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
                            "Iteración/Paso ${uiState.currentStepIndex + 1} de $totalSteps",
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
                        listOf(2000L to "0.5x", 1200L to "1x", 600L to "2x").forEach { (speedMs, label) ->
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
