package com.example.sistemadeambulancias

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.sistemadeambulancias.data.AppDatabase
import com.example.sistemadeambulancias.repository.AmbulanceRepository
import com.example.sistemadeambulancias.ui.screens.MainScreen
import com.example.sistemadeambulancias.ui.theme.SistemaDeAmbulanciasTheme
import com.example.sistemadeambulancias.ui.viewmodels.*

class MainActivity : ComponentActivity() {

    private val repository by lazy {
        val db = AppDatabase.getDatabase(applicationContext)
        AmbulanceRepository(db)
    }

    @Suppress("UNCHECKED_CAST")
    private val viewModelFactory = object : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return when {
                modelClass.isAssignableFrom(MapViewModel::class.java) -> MapViewModel(repository) as T
                modelClass.isAssignableFrom(UnionFindViewModel::class.java) -> UnionFindViewModel(repository) as T
                modelClass.isAssignableFrom(DijkstraViewModel::class.java) -> DijkstraViewModel(repository) as T
                modelClass.isAssignableFrom(BinarySearchViewModel::class.java) -> BinarySearchViewModel(repository) as T
                modelClass.isAssignableFrom(ManagementViewModel::class.java) -> ManagementViewModel(repository) as T
                else -> throw IllegalArgumentException("Unknown ViewModel class $modelClass")
            }
        }
    }

    private val mapViewModel: MapViewModel by viewModels { viewModelFactory }
    private val unionFindViewModel: UnionFindViewModel by viewModels { viewModelFactory }
    private val dijkstraViewModel: DijkstraViewModel by viewModels { viewModelFactory }
    private val binarySearchViewModel: BinarySearchViewModel by viewModels { viewModelFactory }
    private val managementViewModel: ManagementViewModel by viewModels { viewModelFactory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SistemaDeAmbulanciasTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        mapViewModel = mapViewModel,
                        unionFindViewModel = unionFindViewModel,
                        dijkstraViewModel = dijkstraViewModel,
                        binarySearchViewModel = binarySearchViewModel,
                        managementViewModel = managementViewModel
                    )
                }
            }
        }
    }
}
