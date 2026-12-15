package com.example.sistemadeambulancias.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "zones")
data class ZoneEntity(
    @PrimaryKey val id: Int,
    val name: String,         // e.g. "Centro", "Sopocachi", "Miraflores", "Cotahuma", "Zona Sur", "El Alto", "San Antonio", "Mallasa"
    val xRatio: Float,        // Coordinate X on interactive map (0.0 - 1.0)
    val yRatio: Float,        // Coordinate Y on interactive map (0.0 - 1.0)
    val description: String
)
