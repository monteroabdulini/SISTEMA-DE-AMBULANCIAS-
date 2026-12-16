# Rescate · Simulador de respuesta a emergencias

Aplicación web local para explorar la conectividad vial de una ciudad, calcular rutas, asignar una ambulancia disponible y estimar un límite de atención para varias emergencias. Los algoritmos solicitados están implementados en C++17 en archivos separados; ASP.NET Core sirve la interfaz y comunica cada operación con su ejecutable nativo mediante entrada/salida estándar.

## Requisitos en Windows

- .NET 10 SDK
- MSYS2 con el paquete `mingw-w64-ucrt-x86_64-gcc`; el comando `g++` debe estar en el `PATH`.
- Para la instalación UCRT64 predeterminada de MSYS2, agrega `C:\msys64\ucrt64\bin` al `PATH` de Windows. En una terminal ya abierta puedes probarlo temporalmente con:

```powershell
$env:Path = "C:\msys64\ucrt64\bin;$env:Path"
g++ --version
dotnet --version
```

## Ejecutar desde PowerShell

Desde la carpeta raíz del repositorio:

```powershell
cd C:\Users\ABDUL\source\repos\sistemaDeAmbulancias
dotnet run --project .\sistemaDeAmbulancias\sistemaDeAmbulancias.csproj
```

Abre `http://localhost:5187` en el navegador. La compilación genera `union_find.exe`, `dijkstra.exe` y `binary_search.exe` en la carpeta de salida y enlaza estáticamente las bibliotecas de C++.

## Algoritmos C++ (archivos separados)

- `algorithms\union_find.cpp`: agrupa zonas conectadas. Su traza registra cada vía examinada, los representantes consultados y si la unión se realizó o se descartó por redundante; la interfaz anima esos pasos reales.
- `algorithms\dijkstra.cpp`: después de confirmar conectividad, encuentra la ruta de menor tiempo y registra las zonas visitadas.
- `algorithms\binary_search.cpp`: calcula las distancias desde las ambulancias y busca el límite mínimo de tiempo para atender la cantidad de emergencias solicitada.

La sección **Caso hipotético** usa los tres algoritmos en secuencia: Union Find comprueba qué zonas comparten conexión vial con la base; Dijkstra calcula los tiempos mínimos a los puntos seleccionados; búsqueda binaria encuentra el menor límite que alcanza la cantidad de zonas indicada. Es una simulación de cobertura desde una base, no un plan de viajes secuenciales ni un despacho real.

Cada programa es independiente, usa `using namespace std;` y recibe sus datos por entrada estándar. ASP.NET Core elige el ejecutable correspondiente y lee el resultado JSON.

La ciudad inicia con datos de demostración. Desde **Editar mapa** puedes añadir ubicaciones y vías, o eliminar una ubicación. Al eliminarla, también se borran sus vías, se actualizan los identificadores y se quitan las ambulancias o emergencias que estuvieran asignadas a ella. Los cambios se guardan en `sistemaDeAmbulancias\App_Data\city.json` y permanecen después de reiniciar la aplicación.

La búsqueda binaria muestra en cada iteración el intervalo actual, el límite probado y cuántas emergencias cumplen realmente ese tiempo. Union Find resalta por separado las uniones aceptadas y las vías redundantes.
