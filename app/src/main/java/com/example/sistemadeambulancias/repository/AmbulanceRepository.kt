package com.example.sistemadeambulancias.repository

import com.example.sistemadeambulancias.data.*
import com.example.sistemadeambulancias.native.BinarySearchResultKotlin
import com.example.sistemadeambulancias.native.DijkstraResultKotlin
import com.example.sistemadeambulancias.native.NativeAlgorithms
import com.example.sistemadeambulancias.native.UnionFindResult
import kotlinx.coroutines.flow.Flow

class AmbulanceRepository(private val db: AppDatabase) {

    val zones: Flow<List<ZoneEntity>> = db.zoneDao().getAllZones()
    val roads: Flow<List<RoadEntity>> = db.roadDao().getAllRoads()
    val hospitals: Flow<List<HospitalEntity>> = db.hospitalDao().getAllHospitals()
    val ambulances: Flow<List<AmbulanceEntity>> = db.ambulanceDao().getAllAmbulances()
    val emergencies: Flow<List<EmergencyEntity>> = db.emergencyDao().getAllEmergencies()
    val simulationLogs: Flow<List<SimulationLogEntity>> = db.simulationLogDao().getAllLogs()

    suspend fun setRoadAvailability(roadId: Int, isAvailable: Boolean) {
        db.roadDao().setRoadAvailability(roadId, isAvailable)
    }

    suspend fun insertEmergency(emergency: EmergencyEntity): Long {
        return db.emergencyDao().insertEmergency(emergency)
    }

    suspend fun updateEmergency(emergency: EmergencyEntity) {
        db.emergencyDao().updateEmergency(emergency)
    }

    suspend fun updateAmbulance(ambulance: AmbulanceEntity) {
        db.ambulanceDao().updateAmbulance(ambulance)
    }

    suspend fun insertLog(algorithmName: String, inputs: String, result: String, executionTimeMs: Long) {
        db.simulationLogDao().insertLog(
            SimulationLogEntity(
                algorithmName = algorithmName,
                inputsSummary = inputs,
                resultSummary = result,
                executionTimeMs = executionTimeMs
            )
        )
    }

    suspend fun clearLogs() {
        db.simulationLogDao().clearLogs()
    }

    // --- ALGORITHM 1: UNION-FIND (DSU) ---
    suspend fun runUnionFind(): UnionFindResult {
        val startTime = System.currentTimeMillis()
        val zonesList = db.zoneDao().getAllZonesList()
        val roadsList = db.roadDao().getAllRoadsList().filter { it.isAvailable }

        val numNodes = zonesList.size
        val edges = roadsList.map { it.sourceZoneId to it.targetZoneId }

        val result = NativeAlgorithms.runUnionFind(numNodes, edges)
        val execTime = System.currentTimeMillis() - startTime

        insertLog(
            algorithmName = "UNION_FIND",
            inputs = "Zonas: $numNodes, Vías Habilitadas: ${edges.size}",
            result = "Componentes Conectadas: ${result.numComponents}, Pasos: ${result.steps.size}",
            executionTimeMs = execTime
        )

        return result
    }

    // --- ALGORITHM 2: DIJKSTRA ---
    suspend fun runDijkstra(sourceZoneId: Int, targetZoneId: Int): DijkstraResultKotlin {
        val startTime = System.currentTimeMillis()
        val zonesList = db.zoneDao().getAllZonesList()
        val roadsList = db.roadDao().getAllRoadsList().filter { it.isAvailable }

        val numNodes = zonesList.size
        val edgeItems = roadsList.map {
            NativeAlgorithms.EdgeItem(it.sourceZoneId, it.targetZoneId, it.travelTimeMinutes, it.roadName)
        }

        val result = NativeAlgorithms.runDijkstra(numNodes, edgeItems, sourceZoneId, targetZoneId)
        val execTime = System.currentTimeMillis() - startTime

        insertLog(
            algorithmName = "DIJKSTRA",
            inputs = "Origen: Zona $sourceZoneId, Destino: Zona $targetZoneId",
            result = if (result.totalTime >= 0) "Ruta Óptima de ${result.totalTime} min en ${result.path.size} nodos" else "Destino Inalcanzable",
            executionTimeMs = execTime
        )

        return result
    }

    // --- ALGORITHM 3: BINARY SEARCH ON ANSWER ---
    suspend fun runBinarySearchOnAnswer(requiredEmergencies: Int): BinarySearchResultKotlin {
        val startTime = System.currentTimeMillis()
        val zonesList = db.zoneDao().getAllZonesList()
        val roadsList = db.roadDao().getAllRoadsList().filter { it.isAvailable }
        val ambulancesList = db.ambulanceDao().getAllAmbulancesList().filter { it.status == "DISPONIBLE" }
        val emergenciesList = db.emergencyDao().getAllEmergenciesList().filter { it.status == "PENDIENTE" }

        val numNodes = zonesList.size
        val edgeItems = roadsList.map {
            NativeAlgorithms.EdgeItem(it.sourceZoneId, it.targetZoneId, it.travelTimeMinutes, it.roadName)
        }

        val numAmb = if (ambulancesList.isEmpty()) 1 else ambulancesList.size
        val numEm = if (emergenciesList.isEmpty()) 1 else emergenciesList.size

        // Build travel time matrix: travelMatrix[ambulanceIndex][emergencyIndex]
        val travelMatrix = Array(numAmb) { IntArray(numEm) }

        for (aIdx in 0 until numAmb) {
            val ambZone = if (ambulancesList.isNotEmpty()) ambulancesList[aIdx].currentZoneId else 0
            for (eIdx in 0 until numEm) {
                val emZone = if (emergenciesList.isNotEmpty()) emergenciesList[eIdx].zoneId else 0
                val dijkstraRes = NativeAlgorithms.runDijkstra(numNodes, edgeItems, ambZone, emZone)
                travelMatrix[aIdx][eIdx] = if (dijkstraRes.totalTime >= 0) dijkstraRes.totalTime else 999
            }
        }

        val minTime = 0
        val maxTime = 120 // Max 2 hours search bound

        val result = NativeAlgorithms.runBinarySearch(minTime, maxTime, travelMatrix, requiredEmergencies)
        val execTime = System.currentTimeMillis() - startTime

        insertLog(
            algorithmName = "BUSQUEDA_BINARIA",
            inputs = "Ambulancias Disponibles: $numAmb, Emergencias: $numEm, Requeridas: $requiredEmergencies",
            result = "Menor Tiempo Máximo: ${result.optimalTime} min (${result.iterations} iteraciones)",
            executionTimeMs = execTime
        )

        return result
    }
}
