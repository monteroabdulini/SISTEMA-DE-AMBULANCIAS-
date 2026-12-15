package com.example.sistemadeambulancias.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ZoneEntity::class,
        RoadEntity::class,
        HospitalEntity::class,
        AmbulanceEntity::class,
        EmergencyEntity::class,
        SimulationLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun zoneDao(): ZoneDao
    abstract fun roadDao(): RoadDao
    abstract fun hospitalDao(): HospitalDao
    abstract fun ambulanceDao(): AmbulanceDao
    abstract fun emergencyDao(): EmergencyDao
    abstract fun simulationLogDao(): SimulationLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "ambulance_system_database"
                )
                .addCallback(DatabaseCallback())
                .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        populateInitialData(database)
                    }
                }
            }

            private suspend fun populateInitialData(db: AppDatabase) {
                // 1. La Paz Zones (Coordinates for interactive map xRatio, yRatio 0.0 - 1.0)
                val zones = listOf(
                    ZoneEntity(0, "El Alto / Ceja", 0.25f, 0.15f, "Zona alta conectada por la Autopista La Paz - El Alto"),
                    ZoneEntity(1, "Cotahuma", 0.20f, 0.40f, "Sector oeste con laderas e interconexiones a Sopocachi"),
                    ZoneEntity(2, "Centro / San Pedro", 0.45f, 0.35f, "Centro histórico y comercial de La Paz"),
                    ZoneEntity(3, "Sopocachi", 0.40f, 0.55f, "Zona residencial y gubernamental de fácil acceso"),
                    ZoneEntity(4, "Miraflores", 0.65f, 0.40f, "Complejo Hospitalario de La Paz"),
                    ZoneEntity(5, "San Antonio", 0.80f, 0.30f, "Ladera este con conexiones a Miraflores y Villa Fátima"),
                    ZoneEntity(6, "Zona Sur / Obrajes", 0.55f, 0.72f, "Nexo entre el centro y las zonas bajas"),
                    ZoneEntity(7, "Calacoto / Achumani", 0.70f, 0.85f, "Zona residencial baja y centros médicos privados"),
                    ZoneEntity(8, "Mallasa", 0.85f, 0.95f, "Sector extremo sur de la ciudad")
                )
                db.zoneDao().insertZones(zones)

                // 2. Main Roads in La Paz with realistic travel time in minutes
                val roads = listOf(
                    RoadEntity(sourceZoneId = 0, targetZoneId = 2, travelTimeMinutes = 12, roadName = "Autopista La Paz-El Alto"),
                    RoadEntity(sourceZoneId = 0, targetZoneId = 1, travelTimeMinutes = 15, roadName = "Av. Mario Mercado"),
                    RoadEntity(sourceZoneId = 1, targetZoneId = 2, travelTimeMinutes = 8, roadName = "Av. Buenos Aires"),
                    RoadEntity(sourceZoneId = 1, targetZoneId = 3, travelTimeMinutes = 7, roadName = "Av. Landaeta"),
                    RoadEntity(sourceZoneId = 2, targetZoneId = 3, travelTimeMinutes = 5, roadName = "Av. Mariscal Santa Cruz / 16 de Julio"),
                    RoadEntity(sourceZoneId = 2, targetZoneId = 4, travelTimeMinutes = 6, roadName = "Av. Simón Bolívar / Saavedra"),
                    RoadEntity(sourceZoneId = 4, targetZoneId = 5, travelTimeMinutes = 8, roadName = "Av. Pasoskanki"),
                    RoadEntity(sourceZoneId = 3, targetZoneId = 6, travelTimeMinutes = 10, roadName = "Av. del Poeta / Kantutani"),
                    RoadEntity(sourceZoneId = 4, targetZoneId = 6, travelTimeMinutes = 9, roadName = "Av. Zavaleta"),
                    RoadEntity(sourceZoneId = 6, targetZoneId = 7, travelTimeMinutes = 7, roadName = "Av. Hernando Siles"),
                    RoadEntity(sourceZoneId = 7, targetZoneId = 8, travelTimeMinutes = 14, roadName = "Av. La Florida / Mallasa")
                )
                db.roadDao().insertRoads(roads)

                // 3. Main Hospitals
                val hospitals = listOf(
                    HospitalEntity(name = "Hospital de Clínicas", zoneId = 4, totalBeds = 200, availableBeds = 35, phone = "2222000"),
                    HospitalEntity(name = "Hospital del Niño", zoneId = 4, totalBeds = 80, availableBeds = 12, phone = "2223000"),
                    HospitalEntity(name = "Hospital Materno Infantil", zoneId = 4, totalBeds = 150, availableBeds = 20, phone = "2224000"),
                    HospitalEntity(name = "Hospital Arco Iris", zoneId = 5, totalBeds = 100, availableBeds = 18, phone = "2210000"),
                    HospitalEntity(name = "Hospital Municipal Cotahuma", zoneId = 1, totalBeds = 60, availableBeds = 15, phone = "2400000"),
                    HospitalEntity(name = "Hospital Municipal La Portada", zoneId = 0, totalBeds = 70, availableBeds = 22, phone = "2800000"),
                    HospitalEntity(name = "Hospital Municipal Los Pinos", zoneId = 7, totalBeds = 50, availableBeds = 10, phone = "2700000")
                )
                db.hospitalDao().insertHospitals(hospitals)

                // 4. Ambulances Fleet
                val ambulances = listOf(
                    AmbulanceEntity(code = "AMB-101", baseZoneId = 2, currentZoneId = 2, status = "DISPONIBLE", driverName = "Carlos Mamani", type = "SOPORTE_AVANZADO"),
                    AmbulanceEntity(code = "AMB-102", baseZoneId = 3, currentZoneId = 3, status = "DISPONIBLE", driverName = "Juan Quispe", type = "SOPORTE_BASICO"),
                    AmbulanceEntity(code = "AMB-103", baseZoneId = 0, currentZoneId = 0, status = "DISPONIBLE", driverName = "Pedro Condori", type = "SOPORTE_AVANZADO"),
                    AmbulanceEntity(code = "AMB-104", baseZoneId = 4, currentZoneId = 4, status = "DISPONIBLE", driverName = "Mario Flores", type = "SOPORTE_BASICO"),
                    AmbulanceEntity(code = "AMB-105", baseZoneId = 7, currentZoneId = 7, status = "DISPONIBLE", driverName = "Luis Vargas", type = "SOPORTE_AVANZADO"),
                    AmbulanceEntity(code = "AMB-106", baseZoneId = 5, currentZoneId = 5, status = "DISPONIBLE", driverName = "René Mendoza", type = "SOPORTE_BASICO")
                )
                db.ambulanceDao().insertAmbulances(ambulances)

                // 5. Initial Sample Emergencies
                val emergencies = listOf(
                    EmergencyEntity(patientName = "Sra. Carmen Mendoza", description = "Accidente de tránsito con trauma", zoneId = 2, urgency = "ALTA", status = "PENDIENTE"),
                    EmergencyEntity(patientName = "Sr. Roberto Aliaga", description = "Dificultad respiratoria severa", zoneId = 6, urgency = "ALTA", status = "PENDIENTE"),
                    EmergencyEntity(patientName = "Sofía Gutiérrez", description = "Caída con sospecha de fractura", zoneId = 3, urgency = "MEDIA", status = "PENDIENTE")
                )
                for (em in emergencies) {
                    db.emergencyDao().insertEmergency(em)
                }

                // 6. Initial Simulation Log
                db.simulationLogDao().insertLog(
                    SimulationLogEntity(
                        algorithmName = "SISTEMA_INICIALIZADO",
                        inputsSummary = "Inicialización del Mapa de La Paz con 9 zonas, 11 vías y 7 hospitales",
                        resultSummary = "Base de datos local Room creada e inicializada correctamente",
                        executionTimeMs = 5
                    )
                )
            }
        }
    }
}
