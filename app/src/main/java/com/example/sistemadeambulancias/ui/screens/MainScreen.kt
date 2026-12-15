package com.example.sistemadeambulancias.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AltRoute
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.Map
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sistemadeambulancias.native.NativeAlgorithms
import com.example.sistemadeambulancias.ui.viewmodels.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    mapViewModel: MapViewModel,
    unionFindViewModel: UnionFindViewModel,
    dijkstraViewModel: DijkstraViewModel,
    binarySearchViewModel: BinarySearchViewModel,
    managementViewModel: ManagementViewModel
) {
    var selectedScreenIndex by remember { mutableIntStateOf(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Sistema de Ambulancias La Paz",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                        Text(
                            if (NativeAlgorithms.isNativeAvailable()) "⚡ Motor Nativo: C++ NDK (Ultra Rápido)" else "⚙️ Motor: Kotlin (JNI Fallback)",
                            fontSize = 11.sp,
                            color = if (NativeAlgorithms.isNativeAvailable()) Color(0xFF4CAF50) else Color(0xFFFF9800)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = selectedScreenIndex == 0,
                    onClick = { selectedScreenIndex = 0 },
                    icon = { Icon(Icons.Default.Map, contentDescription = "Mapa") },
                    label = { Text("Mapa", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedScreenIndex == 1,
                    onClick = { selectedScreenIndex = 1 },
                    icon = { Icon(Icons.Default.AccountTree, contentDescription = "Union-Find") },
                    label = { Text("UnionFind", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedScreenIndex == 2,
                    onClick = { selectedScreenIndex = 2 },
                    icon = { Icon(Icons.Default.AltRoute, contentDescription = "Dijkstra") },
                    label = { Text("Dijkstra", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedScreenIndex == 3,
                    onClick = { selectedScreenIndex = 3 },
                    icon = { Icon(Icons.Default.HourglassTop, contentDescription = "Binaria") },
                    label = { Text("Binaria", fontSize = 10.sp) }
                )
                NavigationBarItem(
                    selected = selectedScreenIndex == 4,
                    onClick = { selectedScreenIndex = 4 },
                    icon = { Icon(Icons.Default.ListAlt, contentDescription = "Gestión") },
                    label = { Text("Gestión", fontSize = 10.sp) }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (selectedScreenIndex) {
                0 -> MapScreen(mapViewModel)
                1 -> UnionFindScreen(unionFindViewModel)
                2 -> DijkstraScreen(dijkstraViewModel)
                3 -> BinarySearchScreen(binarySearchViewModel)
                4 -> ManagementScreen(managementViewModel)
            }
        }
    }
}
