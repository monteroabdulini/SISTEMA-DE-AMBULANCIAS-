# 🚑 Sistema de Ambulancias - Ciudad de La Paz

Aplicación móvil Android desarrollada con **Jetpack Compose**, **Material 3**, **MVVM**, **Room Database** y un **Motor Algorítmico Nativo en C++ (JNI / NDK)** para la gestión y asignación eficiente de ambulancias en la ciudad de La Paz, Bolivia.

---

## 📌 Algoritmos e Integración C++ NDK

El núcleo de los algoritmos de optimización está desarrollado en **C++17** (`app/src/main/cpp/`) e integrado mediante JNI. Incluye además un puente de respaldo en Kotlin para máxima compatibilidad.

### 1. 🔗 Union-Find (Disjoint Set Union - DSU)
* **Archivo C++**: `union_find.cpp`, `union_find.h`
* **Caso Práctico**: Identifica y agrupa las zonas de la ciudad de La Paz conectadas mediante vías disponibles (`Autopista`, `Av. Buenos Aires`, `Av. del Poeta`, etc.). Permite verificar si una ambulancia puede acceder a una zona de emergencia desde otra y detectar sectores desconectados.
* **Visualizador Animado**:
  * Representación en colores por componente conexa.
  * Animación paso a paso de operaciones `find()`, `unite()` y **Compresión de Caminos (Path Compression)**.
  * Simulación interactiva de bloqueo/desbloqueo de vías en tiempo real.

### 2. ⏱️ Búsqueda Binaria en la Respuesta (Binary Search on Answer)
* **Archivo C++**: `binary_search.cpp`, `binary_search.h`
* **Caso Práctico**: Encuentra el **menor tiempo máximo de respuesta** para atender $K$ emergencias simultáneas mediante una función de factibilidad que evalúa la cobertura de ambulancias en un intervalo $[Low, High]$.
* **Visualizador Animado**:
  * Marcadores dinámicos del intervalo $[Low, High]$ y punto medio $MID$.
  * Indicador de factibilidad (Verde = Factible $\rightarrow R = mid - 1$, Rojo = Insuficiente $\rightarrow L = mid + 1$).
  * Control de reproducción (Play, Pause, Step Next, Step Prev, Velocidades 0.5x, 1x, 2x).

### 3. 🛤️ Algoritmo de Dijkstra (Grafos)
* **Archivo C++**: `dijkstra.cpp`, `dijkstra.h`
* **Caso Práctico**: Encuentra la ruta de menor tiempo entre la ubicación de una ambulancia y los hospitales/zonas de emergencia considerando los tiempos de recorrido de cada vía.
* **Visualizador Animado**:
  * Visualización de extracción de Cola de Prioridades (Priority Queue).
  * Relajación de aristas ($dist[u] + w < dist[v]$) y tabla de distancias mínimas.
  * Resaltado visual en el mapa de La Paz del camino óptimo final.

---

## 🏢 Arquitectura y Base de Datos Local (Room)

La aplicación sigue estrictamente el patrón de arquitectura **MVVM (Model-View-ViewModel)**:

* **Base de Datos Local (Room)**:
  * `ZoneEntity`: Zonas de La Paz (Centro, Sopocachi, Miraflores, Cotahuma, El Alto, San Antonio, Zona Sur, Calacoto, Mallasa).
  * `RoadEntity`: Red vial con tiempos de viaje y estado de disponibilidad.
  * `HospitalEntity`: Hospitales principales (*Hospital de Clínicas*, *Hospital Arco Iris*, *Hospital del Niño*, *Hospital Cotahuma*, etc.) con capacidad de camas.
  * `AmbulanceEntity`: Flota de ambulancias y estado (*Disponible*, *En Camino*, *Mantenimiento*).
  * `EmergencyEntity`: Registro de emergencias con nivel de urgencia (*Alta*, *Media*, *Baja*).
  * `SimulationLogEntity`: Historial de ejecuciones de los algoritmos C++ con tiempo de ejecución en milisegundos.
* **Repository**: `AmbulanceRepository` conecta Room con el motor C++.
* **ViewModels**:
  * `MapViewModel`: Gestión del mapa interactivo de La Paz y despacho en tiempo real.
  * `UnionFindViewModel`: Animación interactiva de componentes DSU.
  * `DijkstraViewModel`: Animación interactiva de Dijkstra.
  * `BinarySearchViewModel`: Animación interactiva de Búsqueda Binaria.
  * `ManagementViewModel`: Gestión CRUD y logs de simulación.

---

## 🎨 Pantallas e Interfaz Gráfica

1. **🗺️ Mapa La Paz**: Mapa interactivo en Canvas con nodos, vías, hospitales, ambulancias y resaltado de rutas óptimas con despacho automático C++.
2. **🔗 Visualizador Union-Find**: Simulación gráfica paso a paso de conectividad de zonas.
3. **🛤️ Visualizador Dijkstra**: Simulación gráfica paso a paso de relajación de aristas y cola de prioridad.
4. **⏱️ Visualizador Búsqueda Binaria**: Simulación gráfica paso a paso del intervalo $[L, R]$ y evaluación de factibilidad.
5. **📋 Gestión & Historial**: Pestañas para administrar Emergencias, Ambulancias, Hospitales y revisar el Historial de logs C++ almacenados en Room.

---

## 🛠️ Requisitos de Compilación

* Android Studio Ladybug / Jellyfish / Hedgehog o superior.
* Android SDK 35/37 (Android 15/16).
* NDK (Side by side) y CMake 3.22.1+ instalado en Android Studio para compilación C++.
