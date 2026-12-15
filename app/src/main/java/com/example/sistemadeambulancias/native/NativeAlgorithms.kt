package com.example.sistemadeambulancias.native

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.util.PriorityQueue

data class UnionFindResult(
    val numComponents: Int,
    val parents: List<Int>,
    val sizes: List<Int>,
    val steps: List<UnionFindStep>
)

data class UnionFindStep(
    val action: String,
    val u: Int? = null,
    val v: Int? = null,
    val node: Int? = null,
    val parent: Int? = null,
    val child: Int? = null,
    val root: Int? = null,
    val newRank: Int? = null,
    val newSize: Int? = null,
    val description: String = ""
)

data class DijkstraResultKotlin(
    val totalTime: Int,
    val path: List<Int>,
    val distances: List<Int>,
    val steps: List<DijkstraStep>
)

data class DijkstraStep(
    val action: String,
    val source: Int? = null,
    val target: Int? = null,
    val node: Int? = null,
    val dist: Int? = null,
    val from: Int? = null,
    val to: Int? = null,
    val weight: Int? = null,
    val road: String? = null,
    val oldDist: Int? = null,
    val newDist: Int? = null,
    val description: String = ""
)

data class BinarySearchResultKotlin(
    val optimalTime: Int,
    val iterations: Int,
    val steps: List<BinarySearchStep>
)

data class BinarySearchStep(
    val action: String,
    val low: Int? = null,
    val high: Int? = null,
    val mid: Int? = null,
    val feasible: Boolean? = null,
    val iteration: Int? = null,
    val optimalTime: Int? = null,
    val description: String = ""
)

object NativeAlgorithms {

    private var isNativeLoaded = false

    init {
        try {
            System.loadLibrary("sistemadeambulancias")
            isNativeLoaded = true
            Log.i("NativeAlgorithms", "Biblioteca nativa C++ cargada exitosamente.")
        } catch (e: UnsatisfiedLinkError) {
            isNativeLoaded = false
            Log.w("NativeAlgorithms", "No se cargó la biblioteca nativa C++. Se usará el motor Kotlin de respaldo.", e)
        }
    }

    fun isNativeAvailable(): Boolean = isNativeLoaded

    // Native C++ Declarations
    private external fun runUnionFindNative(numNodes: Int, edgesArray: IntArray): String
    private external fun runDijkstraNative(
        numNodes: Int,
        edgesFlat: IntArray,
        roadNamesArray: Array<String>,
        source: Int,
        target: Int
    ): String
    private external fun runBinarySearchNative(
        minTime: Int,
        maxTime: Int,
        travelMatrixFlat: IntArray,
        numAmbulances: Int,
        numEmergencies: Int,
        requiredEmergencies: Int
    ): String

    // --- 1. UNION-FIND (DSU) ---
    fun runUnionFind(numNodes: Int, edges: List<Pair<Int, Int>>): UnionFindResult {
        if (isNativeLoaded) {
            try {
                val flatEdges = IntArray(edges.size * 2)
                for (i in edges.indices) {
                    flatEdges[i * 2] = edges[i].first
                    flatEdges[i * 2 + 1] = edges[i].second
                }
                val jsonStr = runUnionFindNative(numNodes, flatEdges)
                return parseUnionFindJson(jsonStr)
            } catch (e: Exception) {
                Log.e("NativeAlgorithms", "Error al ejecutar C++ UnionFind, cambiando a Kotlin", e)
            }
        }
        return runUnionFindFallback(numNodes, edges)
    }

    private fun parseUnionFindJson(jsonStr: String): UnionFindResult {
        val root = JSONObject(jsonStr)
        val numComp = root.getInt("numComponents")
        
        val parentsArr = root.getJSONArray("parents")
        val parents = mutableListOf<Int>()
        for (i in 0 until parentsArr.length()) parents.add(parentsArr.getInt(i))

        val sizesArr = root.getJSONArray("sizes")
        val sizes = mutableListOf<Int>()
        for (i in 0 until sizesArr.length()) sizes.add(sizesArr.getInt(i))

        val stepsArr = root.getJSONArray("steps")
        val steps = mutableListOf<UnionFindStep>()
        for (i in 0 until stepsArr.length()) {
            val obj = stepsArr.getJSONObject(i)
            val action = obj.getString("action")
            val desc = when (action) {
                "UNITE_START" -> "Iniciando Unión entre Zona ${obj.optInt("u")} y Zona ${obj.optInt("v")}"
                "FIND_STEP" -> "Find: Buscando padre de Zona ${obj.optInt("node")} (Padre actual: ${obj.optInt("parent")})"
                "PATH_COMPRESSION" -> "Compresión de Camino: Zona ${obj.optInt("node")} apunta directamente a raíz ${obj.optInt("newParent")}"
                "LINK" -> "Uniendo árbol de Zona ${obj.optInt("child")} al representante Zona ${obj.optInt("parent")}"
                "LINK_SAME_RANK" -> "Mismo rango: Uniendo Zona ${obj.optInt("child")} a ${obj.optInt("parent")}. Nuevo rango: ${obj.optInt("newRank")}"
                "ALREADY_CONNECTED" -> "Zonas ya están en la misma componente conectada (Raíz ${obj.optInt("root")})"
                else -> action
            }
            steps.add(
                UnionFindStep(
                    action = action,
                    u = if (obj.has("u")) obj.getInt("u") else null,
                    v = if (obj.has("v")) obj.getInt("v") else null,
                    node = if (obj.has("node")) obj.getInt("node") else null,
                    parent = if (obj.has("parent")) obj.getInt("parent") else null,
                    child = if (obj.has("child")) obj.getInt("child") else null,
                    root = if (obj.has("root")) obj.getInt("root") else null,
                    newRank = if (obj.has("newRank")) obj.getInt("newRank") else null,
                    newSize = if (obj.has("newSize")) obj.getInt("newSize") else null,
                    description = desc
                )
            )
        }
        return UnionFindResult(numComp, parents, sizes, steps)
    }

    private fun runUnionFindFallback(numNodes: Int, edges: List<Pair<Int, Int>>): UnionFindResult {
        val parent = IntArray(numNodes) { it }
        val rank = IntArray(numNodes) { 0 }
        val size = IntArray(numNodes) { 1 }
        var components = numNodes
        val steps = mutableListOf<UnionFindStep>()

        fun find(i: Int): Int {
            var curr = i
            while (curr != parent[curr]) {
                steps.add(UnionFindStep("FIND_STEP", node = curr, parent = parent[curr], description = "Busca padre de Zona $curr (Padre actual: ${parent[curr]})"))
                curr = parent[curr]
            }
            val root = curr
            var ptr = i
            while (ptr != root) {
                val nxt = parent[ptr]
                parent[ptr] = root
                steps.add(UnionFindStep("PATH_COMPRESSION", node = ptr, parent = root, description = "Compresión de Camino: Zona $ptr apunta a la raíz $root"))
                ptr = nxt
            }
            return root
        }

        for ((u, v) in edges) {
            steps.add(UnionFindStep("UNITE_START", u = u, v = v, description = "Uniendo vía disponible entre Zona $u y Zona $v"))
            val rU = find(u)
            val rV = find(v)

            if (rU != rV) {
                if (rank[rU] < rank[rV]) {
                    parent[rU] = rV
                    size[rV] += size[rU]
                    steps.add(UnionFindStep("LINK", child = rU, parent = rV, newSize = size[rV], description = "Uniendo árbol de Zona $rU a Zona $rV"))
                } else if (rank[rU] > rank[rV]) {
                    parent[rV] = rU
                    size[rU] += size[rV]
                    steps.add(UnionFindStep("LINK", child = rV, parent = rU, newSize = size[rU], description = "Uniendo árbol de Zona $rV a Zona $rU"))
                } else {
                    parent[rV] = rU
                    rank[rU]++
                    size[rU] += size[rV]
                    steps.add(UnionFindStep("LINK_SAME_RANK", child = rV, parent = rU, newRank = rank[rU], newSize = size[rU], description = "Igual rango: Uniendo Zona $rV a $rU. Nuevo rango: ${rank[rU]}"))
                }
                components--
            } else {
                steps.add(UnionFindStep("ALREADY_CONNECTED", root = rU, description = "Zona $u y Zona $v ya estaban conectadas en el conjunto $rU"))
            }
        }

        return UnionFindResult(components, parent.toList(), size.toList(), steps)
    }

    // --- 2. DIJKSTRA ---
    data class EdgeItem(val u: Int, val v: Int, val weight: Int, val roadName: String)

    fun runDijkstra(
        numNodes: Int,
        edges: List<EdgeItem>,
        source: Int,
        target: Int
    ): DijkstraResultKotlin {
        if (isNativeLoaded) {
            try {
                val flatEdges = IntArray(edges.size * 3)
                val roadNames = Array(edges.size) { "" }
                for (i in edges.indices) {
                    flatEdges[i * 3] = edges[i].u
                    flatEdges[i * 3 + 1] = edges[i].v
                    flatEdges[i * 3 + 2] = edges[i].weight
                    roadNames[i] = edges[i].roadName
                }
                val jsonStr = runDijkstraNative(numNodes, flatEdges, roadNames, source, target)
                return parseDijkstraJson(jsonStr)
            } catch (e: Exception) {
                Log.e("NativeAlgorithms", "Error al ejecutar C++ Dijkstra, cambiando a Kotlin", e)
            }
        }
        return runDijkstraFallback(numNodes, edges, source, target)
    }

    private fun parseDijkstraJson(jsonStr: String): DijkstraResultKotlin {
        val root = JSONObject(jsonStr)
        val totalTime = root.getInt("totalTime")
        val pathArr = root.getJSONArray("path")
        val path = mutableListOf<Int>()
        for (i in 0 until pathArr.length()) path.add(pathArr.getInt(i))

        val distArr = root.getJSONArray("distances")
        val dists = mutableListOf<Int>()
        for (i in 0 until distArr.length()) dists.add(distArr.getInt(i))

        val stepsArr = root.getJSONArray("steps")
        val steps = mutableListOf<DijkstraStep>()
        for (i in 0 until stepsArr.length()) {
            val obj = stepsArr.getJSONObject(i)
            val action = obj.getString("action")
            val desc = when (action) {
                "INIT" -> "Inicializando Dijkstra desde Origen Zona ${obj.optInt("source")} hasta Destino Zona ${obj.optInt("target")}"
                "VISIT_NODE" -> "Extrayendo de Priority Queue: Zona ${obj.optInt("node")} con distancia actual de ${obj.optInt("dist")} min"
                "EXAMINE_EDGE" -> "Examinando vía '${obj.optString("road")}' de Zona ${obj.optInt("from")} a Zona ${obj.optInt("to")} (Tiempo: ${obj.optInt("weight")} min)"
                "RELAX_EDGE" -> "¡Relajación de arista! Se actualiza tiempo mínimo a Zona ${obj.optInt("to")}: de ${if (obj.optInt("oldDist") > 1e8.toInt()) "∞" else obj.optInt("oldDist")} a ${obj.optInt("newDist")} min"
                "REACH_TARGET" -> "¡Destino alcanzado! Zona ${obj.optInt("target")} alcanzada en tiempo óptimo de ${obj.optInt("totalDist")} min"
                else -> action
            }
            steps.add(
                DijkstraStep(
                    action = action,
                    source = if (obj.has("source")) obj.getInt("source") else null,
                    target = if (obj.has("target")) obj.getInt("target") else null,
                    node = if (obj.has("node")) obj.getInt("node") else null,
                    dist = if (obj.has("dist")) obj.getInt("dist") else null,
                    from = if (obj.has("from")) obj.getInt("from") else null,
                    to = if (obj.has("to")) obj.getInt("to") else null,
                    weight = if (obj.has("weight")) obj.getInt("weight") else null,
                    road = if (obj.has("road")) obj.getString("road") else null,
                    oldDist = if (obj.has("oldDist")) obj.getInt("oldDist") else null,
                    newDist = if (obj.has("newDist")) obj.getInt("newDist") else null,
                    description = desc
                )
            )
        }
        return DijkstraResultKotlin(totalTime, path, dists, steps)
    }

    private fun runDijkstraFallback(
        numNodes: Int,
        edges: List<EdgeItem>,
        source: Int,
        target: Int
    ): DijkstraResultKotlin {
        val adj = Array(numNodes) { mutableListOf<EdgeItem>() }
        for (e in edges) {
            adj[e.u].add(e)
            adj[e.v].add(EdgeItem(e.v, e.u, e.weight, e.roadName))
        }

        val dist = IntArray(numNodes) { 1e9.toInt() }
        val parent = IntArray(numNodes) { -1 }
        val visited = BooleanArray(numNodes) { false }
        val steps = mutableListOf<DijkstraStep>()

        dist[source] = 0
        val pq = PriorityQueue<Pair<Int, Int>>(compareBy { it.first })
        pq.add(0 to source)

        steps.add(DijkstraStep("INIT", source = source, target = target, description = "Inicializando Dijkstra desde Zona $source hacia Zona $target"))

        while (pq.isNotEmpty()) {
            val (d, u) = pq.poll()!!
            if (visited[u]) continue
            visited[u] = true

            steps.add(DijkstraStep("VISIT_NODE", node = u, dist = d, description = "Procesando Zona $u (Distancia acumulada: $d min)"))

            if (u == target) {
                steps.add(DijkstraStep("REACH_TARGET", target = target, dist = d, description = "¡Llegamos a la Zona Destino $target en $d minutos!"))
                break
            }

            for (edge in adj[u]) {
                val v = edge.v
                val w = edge.weight
                steps.add(DijkstraStep("EXAMINE_EDGE", from = u, to = v, weight = w, road = edge.roadName, description = "Evaluando vía '${edge.roadName}' hacia Zona $v"))

                if (dist[u] + w < dist[v]) {
                    val oldD = dist[v]
                    dist[v] = dist[u] + w
                    parent[v] = u
                    pq.add(dist[v] to v)
                    steps.add(DijkstraStep("RELAX_EDGE", from = u, to = v, oldDist = oldD, newDist = dist[v], description = "¡Camino más corto! Distancia a Zona $v actualizada a ${dist[v]} min"))
                }
            }
        }

        val path = mutableListOf<Int>()
        if (dist[target] != 1e9.toInt()) {
            var curr = target
            while (curr != -1) {
                path.add(curr)
                curr = parent[curr]
            }
            path.reverse()
        }

        return DijkstraResultKotlin(
            totalTime = if (dist[target] == 1e9.toInt()) -1 else dist[target],
            path = path,
            distances = dist.toList(),
            steps = steps
        )
    }

    // --- 3. BINARY SEARCH ON ANSWER ---
    fun runBinarySearch(
        minTime: Int,
        maxTime: Int,
        travelMatrix: Array<IntArray>,
        requiredEmergencies: Int
    ): BinarySearchResultKotlin {
        val numAmb = travelMatrix.size
        val numEm = if (travelMatrix.isNotEmpty()) travelMatrix[0].size else 0

        if (isNativeLoaded) {
            try {
                val flatMatrix = IntArray(numAmb * numEm)
                for (a in 0 until numAmb) {
                    for (e in 0 until numEm) {
                        flatMatrix[a * numEm + e] = travelMatrix[a][e]
                    }
                }
                val jsonStr = runBinarySearchNative(minTime, maxTime, flatMatrix, numAmb, numEm, requiredEmergencies)
                return parseBinarySearchJson(jsonStr)
            } catch (e: Exception) {
                Log.e("NativeAlgorithms", "Error al ejecutar C++ BinarySearch, cambiando a Kotlin", e)
            }
        }
        return runBinarySearchFallback(minTime, maxTime, travelMatrix, requiredEmergencies)
    }

    private fun parseBinarySearchJson(jsonStr: String): BinarySearchResultKotlin {
        val root = JSONObject(jsonStr)
        val optimalTime = root.getInt("optimalTime")
        val iterations = root.getInt("iterations")
        val stepsArr = root.getJSONArray("steps")
        val steps = mutableListOf<BinarySearchStep>()

        for (i in 0 until stepsArr.length()) {
            val obj = stepsArr.getJSONObject(i)
            val action = obj.getString("action")
            val desc = when (action) {
                "INIT" -> "Rango inicial de búsqueda: [${obj.optInt("low")} min, ${obj.optInt("high")} min]. Emergencias requeridas: ${obj.optInt("required")}"
                "EVALUATE_MID" -> "Paso ${obj.optInt("iteration")}: Probando tiempo límite MID = ${obj.optInt("mid")} min. ¿Es factible?: ${if (obj.optBoolean("feasible")) "SÍ (Factible)" else "NO (Insuficiente)"}"
                "NEW_BEST" -> "¡Factible! Se registra nuevo mejor tiempo máximo = ${obj.optInt("bestTime")} min. Reduciendo límite superior High a ${obj.optInt("newHigh")}"
                "INCREASE_TIME" -> "No fue factible atender todas las emergencias. Incrementando límite inferior Low a ${obj.optInt("newLow")}"
                "FINISHED" -> "Búsqueda Binaria finalizada. Menor tiempo máximo posible de atención: ${obj.optInt("optimalTime")} minutos"
                else -> action
            }
            steps.add(
                BinarySearchStep(
                    action = action,
                    low = if (obj.has("low")) obj.getInt("low") else null,
                    high = if (obj.has("high")) obj.getInt("high") else null,
                    mid = if (obj.has("mid")) obj.getInt("mid") else null,
                    feasible = if (obj.has("feasible")) obj.getBoolean("feasible") else null,
                    iteration = if (obj.has("iteration")) obj.getInt("iteration") else null,
                    optimalTime = if (obj.has("optimalTime")) obj.getInt("optimalTime") else null,
                    description = desc
                )
            )
        }
        return BinarySearchResultKotlin(optimalTime, iterations, steps)
    }

    private fun runBinarySearchFallback(
        minTime: Int,
        maxTime: Int,
        travelMatrix: Array<IntArray>,
        requiredEmergencies: Int
    ): BinarySearchResultKotlin {
        var L = minTime
        var R = maxTime
        var best = -1
        var iterations = 0
        val steps = mutableListOf<BinarySearchStep>()

        steps.add(BinarySearchStep("INIT", low = L, high = R, description = "Inicializando Búsqueda Binaria en la respuesta [Low: $L, High: $R]"))

        fun isFeasible(timeLimit: Int): Boolean {
            var covered = 0
            val numEm = if (travelMatrix.isNotEmpty()) travelMatrix[0].size else 0
            for (e in 0 until numEm) {
                var ok = false
                for (a in travelMatrix.indices) {
                    val t = travelMatrix[a][e]
                    if (t in 0..timeLimit) {
                        ok = true
                        break
                    }
                }
                if (ok) covered++
            }
            return covered >= requiredEmergencies
        }

        while (L <= R) {
            iterations++
            val mid = L + (R - L) / 2
            val feasible = isFeasible(mid)

            steps.add(BinarySearchStep("EVALUATE_MID", low = L, high = R, mid = mid, feasible = feasible, iteration = iterations, description = "Iteración $iterations: Probando MID = $mid min. ¿Es factible atender $requiredEmergencies emergencias?: ${if (feasible) "SÍ" else "NO"}"))

            if (feasible) {
                best = mid
                R = mid - 1
                steps.add(BinarySearchStep("NEW_BEST", optimalTime = best, high = R, description = "Tiempo $mid min es posible. Ajustando High = $R"))
            } else {
                L = mid + 1
                steps.add(BinarySearchStep("INCREASE_TIME", low = L, description = "Tiempo $mid min no alcanza. Ajustando Low = $L"))
            }
        }

        steps.add(BinarySearchStep("FINISHED", optimalTime = best, iteration = iterations, description = "Mínimo tiempo máximo óptimo encontrado: $best minutos"))

        return BinarySearchResultKotlin(best, iterations, steps)
    }
}
