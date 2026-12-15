package com.example.sistemadeambulancias.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "emergencies")
data class EmergencyEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val patientName: String,
    val description: String,
    val zoneId: Int,
    val urgency: String,              // "ALTA", "MEDIA", "BAJA"
    val status: String,               // "PENDIENTE", "EN_ATENCION", "COMPLETADA"
    val assignedAmbulanceId: Int? = null,
    val assignedHospitalId: Int? = null,
    val createdTimestamp: Long = System.currentTimeMillis(),
    val responseTimeMinutes: Int? = null
)
