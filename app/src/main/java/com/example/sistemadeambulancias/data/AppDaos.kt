package com.example.sistemadeambulancias.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ZoneDao {
    @Query("SELECT * FROM zones ORDER BY id ASC")
    fun getAllZones(): Flow<List<ZoneEntity>>

    @Query("SELECT * FROM zones ORDER BY id ASC")
    suspend fun getAllZonesList(): List<ZoneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertZones(zones: List<ZoneEntity>)
}

@Dao
interface RoadDao {
    @Query("SELECT * FROM roads")
    fun getAllRoads(): Flow<List<RoadEntity>>

    @Query("SELECT * FROM roads")
    suspend fun getAllRoadsList(): List<RoadEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoads(roads: List<RoadEntity>)

    @Update
    suspend fun updateRoad(road: RoadEntity)

    @Query("UPDATE roads SET isAvailable = :isAvailable WHERE id = :roadId")
    suspend fun setRoadAvailability(roadId: Int, isAvailable: Boolean)
}

@Dao
interface HospitalDao {
    @Query("SELECT * FROM hospitals")
    fun getAllHospitals(): Flow<List<HospitalEntity>>

    @Query("SELECT * FROM hospitals")
    suspend fun getAllHospitalsList(): List<HospitalEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHospitals(hospitals: List<HospitalEntity>)

    @Update
    suspend fun updateHospital(hospital: HospitalEntity)
}

@Dao
interface AmbulanceDao {
    @Query("SELECT * FROM ambulances")
    fun getAllAmbulances(): Flow<List<AmbulanceEntity>>

    @Query("SELECT * FROM ambulances")
    suspend fun getAllAmbulancesList(): List<AmbulanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAmbulances(ambulances: List<AmbulanceEntity>)

    @Update
    suspend fun updateAmbulance(ambulance: AmbulanceEntity)
}

@Dao
interface EmergencyDao {
    @Query("SELECT * FROM emergencies ORDER BY createdTimestamp DESC")
    fun getAllEmergencies(): Flow<List<EmergencyEntity>>

    @Query("SELECT * FROM emergencies ORDER BY createdTimestamp DESC")
    suspend fun getAllEmergenciesList(): List<EmergencyEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmergency(emergency: EmergencyEntity): Long

    @Update
    suspend fun updateEmergency(emergency: EmergencyEntity)
}

@Dao
interface SimulationLogDao {
    @Query("SELECT * FROM simulation_logs ORDER BY timestamp DESC")
    fun getAllLogs(): Flow<List<SimulationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: SimulationLogEntity)

    @Query("DELETE FROM simulation_logs")
    suspend fun clearLogs()
}
