package com.example.sistemadeambulancias.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ambulances")
data class AmbulanceEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val code: String,          // e.g., "AMB-01"
    val baseZoneId: Int,
    val currentZoneId: Int,
    val status: String,        // "DISPONIBLE", "EN_CAMINO", "OCUPADO", "MANTENIMIENTO"
    val driverName: String,
    val type: String           // "SOPORTE_BASICO", "SOPORTE_AVANZADO"
)
