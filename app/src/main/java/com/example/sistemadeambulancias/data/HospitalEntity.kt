package com.example.sistemadeambulancias.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "hospitals")
data class HospitalEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val zoneId: Int,
    val totalBeds: Int,
    val availableBeds: Int,
    val phone: String
)
