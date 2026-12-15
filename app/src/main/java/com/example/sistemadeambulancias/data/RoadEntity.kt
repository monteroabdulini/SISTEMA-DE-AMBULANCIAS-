package com.example.sistemadeambulancias.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "roads")
data class RoadEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val sourceZoneId: Int,
    val targetZoneId: Int,
    val travelTimeMinutes: Int,
    val roadName: String,
    val isAvailable: Boolean = true // Used for Union-Find road availability
)
