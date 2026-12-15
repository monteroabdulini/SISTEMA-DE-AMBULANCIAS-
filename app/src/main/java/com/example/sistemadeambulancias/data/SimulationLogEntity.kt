package com.example.sistemadeambulancias.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "simulation_logs")
data class SimulationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val algorithmName: String,     // "UNION_FIND", "DIJKSTRA", "BUSQUEDA_BINARIA"
    val inputsSummary: String,
    val resultSummary: String,
    val executionTimeMs: Long,
    val timestamp: Long = System.currentTimeMillis()
)
