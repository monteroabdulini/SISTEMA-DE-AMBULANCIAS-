using Microsoft.AspNetCore.Builder;
using System.Diagnostics;
using System.Text;
using System.Text.Json;

var builder = WebApplication.CreateBuilder(args);
var app = builder.Build();
City.Initialize(app.Environment.ContentRootPath);

app.UseDefaultFiles();
app.UseStaticFiles();

app.MapGet("/api/city", async (CancellationToken cancellationToken) =>
{
    var city = City.Snapshot();
    var input = GraphInput(city);
    var result = await RunAlgorithmAsync("components", input, cancellationToken);
    var componentIds = result.GetProperty("components").EnumerateArray()
        .Select(value => value.GetInt32()).ToArray();
    var unions = ReadUnionSteps(result);

    return Results.Ok(new
    {
        zones = city.Zones,
        roads = city.Roads,
        ambulances = city.Ambulances,
        emergencies = city.Emergencies,
        hospitals = city.Zones.Where(zone => zone.Kind == "hospital"),
        componentCount = result.GetProperty("count").GetInt32(),
        componentIds,
        unions,
        dataFile = "App_Data/city.json"
    });
});

app.MapPost("/api/zones", (CreateZoneRequest request) =>
{
    var name = request.Name?.Trim();
    if (string.IsNullOrWhiteSpace(name) || name.Length > 60)
    {
        return Results.BadRequest(new { message = "Escribe un nombre de zona de 1 a 60 caracteres." });
    }
    if (request.Kind is not ("district" or "hospital"))
    {
        return Results.BadRequest(new { message = "El tipo debe ser zona o hospital." });
    }
    if (request.X is < 2 or > 98 || request.Y is < 2 or > 98)
    {
        return Results.BadRequest(new { message = "El punto del mapa debe estar dentro de sus límites." });
    }

    try
    {
        var zone = City.AddZone(name, request.Kind, request.X, request.Y);
        return Results.Created($"/api/zones/{zone.Id}", zone);
    }
    catch (InvalidOperationException exception)
    {
        return Results.Conflict(new { message = exception.Message });
    }
});

app.MapDelete("/api/zones/{id:int}", (int id) =>
{
    var city = City.Snapshot();
    if (!City.IsValidZone(city, id))
    {
        return Results.NotFound(new { message = "La ubicación seleccionada ya no existe." });
    }
    if (city.Zones.Length <= 1)
    {
        return Results.Conflict(new { message = "Debe quedar al menos una ubicación en el mapa." });
    }

    var deleted = City.DeleteZone(id);
    return Results.Ok(new
    {
        zone = deleted.Zone,
        roadsRemoved = deleted.RoadsRemoved,
        ambulancesRemoved = deleted.AmbulancesRemoved,
        emergenciesRemoved = deleted.EmergenciesRemoved
    });
});

app.MapPost("/api/roads", (CreateRoadRequest request) =>
{
    var city = City.Snapshot();
    if (request.FromZoneId == request.ToZoneId ||
        !City.IsValidZone(city, request.FromZoneId) || !City.IsValidZone(city, request.ToZoneId))
    {
        return Results.BadRequest(new { message = "Selecciona dos zonas distintas y válidas." });
    }
    if (request.Minutes is < 1 or > 1440)
    {
        return Results.BadRequest(new { message = "El tiempo debe estar entre 1 y 1440 minutos." });
    }

    var (road, updated) = City.AddOrUpdateRoad(request.FromZoneId, request.ToZoneId, request.Minutes);
    return Results.Ok(new { road, updated });
});

app.MapPost("/api/route", async (RouteRequest request, CancellationToken cancellationToken) =>
{
    var city = City.Snapshot();
    if (!City.IsValidZone(city, request.FromZoneId) || !City.IsValidZone(city, request.ToZoneId))
    {
        return Results.BadRequest(new { message = "Selecciona dos zonas válidas." });
    }

    var connectivity = await FindConnectivityAsync(city, cancellationToken);
    var originComponent = connectivity.ComponentIds[request.FromZoneId];
    var destinationComponent = connectivity.ComponentIds[request.ToZoneId];
    var relevantUnions = connectivity.Unions
        .Where(step => step.Component == originComponent || step.Component == destinationComponent)
        .ToArray();
    if (originComponent != destinationComponent)
    {
        return Results.Ok(new
        {
            route = new
            {
                reachable = false,
                connected = false,
                minutes = (int?)null,
                path = Array.Empty<string>(),
                pathIds = Array.Empty<int>(),
                trace = Array.Empty<int>(),
                message = "Union Find recorrió las conexiones: origen y destino quedaron en componentes distintos."
            },
            unionSteps = relevantUnions
        });
    }

    var result = await FindRouteAsync(city, request.FromZoneId, request.ToZoneId, cancellationToken);
    return Results.Ok(new
    {
        route = DescribeRoute(result, city),
        unionSteps = relevantUnions
    });
});

app.MapPost("/api/dispatch", async (DispatchRequest request, CancellationToken cancellationToken) =>
{
    var city = City.Snapshot();
    var emergency = city.Emergencies.SingleOrDefault(item => item.Id == request.EmergencyId);
    if (emergency is null)
    {
        return Results.BadRequest(new { message = "Selecciona una emergencia válida." });
    }

    var connectivity = await FindConnectivityAsync(city, cancellationToken);
    var componentIds = connectivity.ComponentIds;
    var availableAmbulances = city.Ambulances.Where(item => item.Available).ToArray();
    var candidates = new List<(Ambulance Ambulance, JsonElement Route)>();
    foreach (var ambulance in availableAmbulances)
    {
        if (componentIds[ambulance.ZoneId] != componentIds[emergency.ZoneId])
        {
            continue;
        }

        var route = await FindRouteAsync(city, ambulance.ZoneId, emergency.ZoneId, cancellationToken);
        if (route.GetProperty("reachable").GetBoolean())
        {
            candidates.Add((ambulance, route));
        }
    }

    var selected = candidates.OrderBy(candidate => candidate.Route.GetProperty("minutes").GetInt32())
        .ThenBy(candidate => candidate.Ambulance.Id)
        .FirstOrDefault();
    if (selected.Ambulance is null)
    {
        return Results.Conflict(new { message = "Ninguna ambulancia disponible puede llegar a esta emergencia." });
    }

    var hospitalCandidates = new List<(Zone Hospital, JsonElement Route)>();
    foreach (var hospital in city.Zones.Where(zone => zone.Kind == "hospital"))
    {
        if (componentIds[hospital.Id] != componentIds[emergency.ZoneId])
        {
            continue;
        }

        var route = await FindRouteAsync(city, emergency.ZoneId, hospital.Id, cancellationToken);
        if (route.GetProperty("reachable").GetBoolean())
        {
            hospitalCandidates.Add((hospital, route));
        }
    }

    var nearestHospital = hospitalCandidates.OrderBy(candidate => candidate.Route.GetProperty("minutes").GetInt32())
        .FirstOrDefault();

    return Results.Ok(new
    {
        simulated = true,
        emergency,
        ambulance = selected.Ambulance,
        response = DescribeRoute(selected.Route, city),
        hospital = nearestHospital.Hospital,
        transport = nearestHospital.Hospital is null ? null : DescribeRoute(nearestHospital.Route, city)
    });
});

app.MapPost("/api/scenario", async (HypotheticalScenarioRequest request, CancellationToken cancellationToken) =>
{
    var city = City.Snapshot();
    if (!City.IsValidZone(city, request.AmbulanceZoneId))
    {
        return Results.BadRequest(new { message = "Selecciona una ubicación válida para la ambulancia hipotética." });
    }
    if (request.EmergencyZoneIds is null || request.EmergencyZoneIds.Length == 0 ||
        request.EmergencyZoneIds.Any(id => !City.IsValidZone(city, id)) ||
        request.EmergencyZoneIds.Distinct().Count() != request.EmergencyZoneIds.Length)
    {
        return Results.BadRequest(new { message = "Selecciona una o más zonas de emergencia distintas." });
    }
    if (request.RequiredCount < 1 || request.RequiredCount > request.EmergencyZoneIds.Length)
    {
        return Results.BadRequest(new { message = "La cantidad a cubrir debe estar entre 1 y las zonas seleccionadas." });
    }

    var connectivity = await FindConnectivityAsync(city, cancellationToken);
    var originComponent = connectivity.ComponentIds[request.AmbulanceZoneId];
    var relevantComponents = request.EmergencyZoneIds
        .Select(id => connectivity.ComponentIds[id]).Append(originComponent).Distinct().ToHashSet();
    var relevantUnions = connectivity.Unions.Where(step => relevantComponents.Contains(step.Component)).ToArray();

    var routes = new List<ScenarioRoute>();
    foreach (var emergencyZoneId in request.EmergencyZoneIds)
    {
        if (connectivity.ComponentIds[emergencyZoneId] != originComponent)
        {
            routes.Add(new ScenarioRoute(
                emergencyZoneId, city.Zones[emergencyZoneId].Name, false, null,
                Array.Empty<string>(), Array.Empty<int>(), Array.Empty<int>()));
            continue;
        }

        var route = await FindRouteAsync(city, request.AmbulanceZoneId, emergencyZoneId, cancellationToken);
        var pathIds = route.GetProperty("path").EnumerateArray().Select(value => value.GetInt32()).ToArray();
        var trace = route.GetProperty("trace").EnumerateArray().Select(value => value.GetInt32()).ToArray();
        routes.Add(new ScenarioRoute(
            emergencyZoneId,
            city.Zones[emergencyZoneId].Name,
            true,
            route.GetProperty("minutes").GetInt32(),
            pathIds.Select(id => city.Zones[id].Name).ToArray(),
            pathIds,
            trace));
    }

    var input = new StringBuilder();
    input.Append(city.Zones.Length).Append(' ')
        .Append(city.Roads.Length).Append(" 1 ")
        .Append(request.EmergencyZoneIds.Length).Append(' ')
        .Append(request.RequiredCount).Append(' ')
        .Append(request.AmbulanceZoneId).Append(' ');
    foreach (var emergencyZoneId in request.EmergencyZoneIds)
    {
        input.Append(emergencyZoneId).Append(' ');
    }
    AppendRoads(input, city);
    var coverage = await RunAlgorithmAsync("coverage", input.ToString(), cancellationToken);
    var steps = coverage.TryGetProperty("binarySteps", out var binarySteps)
        ? binarySteps.EnumerateArray().Select(item => new
        {
            low = item.GetProperty("low").GetInt32(),
            high = item.GetProperty("high").GetInt32(),
            middle = item.GetProperty("middle").GetInt32(),
            feasible = item.GetProperty("feasible").GetBoolean(),
            coveredCount = item.GetProperty("coveredCount").GetInt32()
        }).ToArray()
        : Array.Empty<object>();

    return Results.Ok(new
    {
        ambulanceZoneId = request.AmbulanceZoneId,
        ambulanceZoneName = city.Zones[request.AmbulanceZoneId].Name,
        requiredCount = request.RequiredCount,
        possible = coverage.GetProperty("possible").GetBoolean(),
        minimumMaximumMinutes = coverage.GetProperty("possible").GetBoolean()
            ? coverage.GetProperty("minutes").GetInt32()
            : (int?)null,
        routes,
        binarySteps = steps,
        unionSteps = relevantUnions,
        connectedComponent = originComponent
    });
});

app.MapPost("/api/coverage", async (CoverageRequest request, CancellationToken cancellationToken) =>
{
    var city = City.Snapshot();
    if (request.RequiredCount < 1 || request.RequiredCount > city.Emergencies.Length)
    {
        return Results.BadRequest(new
        {
            message = $"La cantidad debe estar entre 1 y {city.Emergencies.Length}."
        });
    }

    var availableAmbulances = city.Ambulances.Where(item => item.Available).ToArray();
    if (availableAmbulances.Length == 0)
    {
        return Results.Ok(new
        {
            possible = false,
            requiredCount = request.RequiredCount,
            minimumMaximumMinutes = (int?)null,
            responseTimes = city.Emergencies.Select(item => new
            {
                zoneId = item.ZoneId,
                zoneName = city.Zones[item.ZoneId].Name,
                minutes = -1
            }).ToArray(),
            binarySteps = Array.Empty<object>()
        });
    }

    var input = new StringBuilder();
    input.Append(city.Zones.Length).Append(' ')
        .Append(city.Roads.Length).Append(' ')
        .Append(availableAmbulances.Length).Append(' ')
        .Append(city.Emergencies.Length).Append(' ')
        .Append(request.RequiredCount).Append(' ');
    foreach (var ambulance in availableAmbulances)
    {
        input.Append(ambulance.ZoneId).Append(' ');
    }

    foreach (var emergency in city.Emergencies)
    {
        input.Append(emergency.ZoneId).Append(' ');
    }

    AppendRoads(input, city);
    var result = await RunAlgorithmAsync("coverage", input.ToString(), cancellationToken);
    var responseTimes = result.GetProperty("responses").EnumerateArray().Select(item => new
    {
        zoneId = item.GetProperty("zoneId").GetInt32(),
        zoneName = city.Zones[item.GetProperty("zoneId").GetInt32()].Name,
        minutes = item.GetProperty("minutes").GetInt32()
    }).ToArray();

    var possible = result.GetProperty("possible").GetBoolean();
    var binarySteps = possible && result.TryGetProperty("binarySteps", out var stepsElement)
        ? stepsElement.EnumerateArray().Select(item => new
        {
            low = item.GetProperty("low").GetInt32(),
            high = item.GetProperty("high").GetInt32(),
            middle = item.GetProperty("middle").GetInt32(),
            feasible = item.GetProperty("feasible").GetBoolean(),
            coveredCount = item.GetProperty("coveredCount").GetInt32()
        }).ToArray()
        : Array.Empty<object>();

    return Results.Ok(new
    {
        possible,
        requiredCount = request.RequiredCount,
        minimumMaximumMinutes = possible
            ? result.GetProperty("minutes").GetInt32()
            : (int?)null,
        responseTimes,
        binarySteps
    });
});

app.Run();

static async Task<ConnectivityResult> FindConnectivityAsync(CitySnapshot city, CancellationToken cancellationToken)
{
    var result = await RunAlgorithmAsync("components", GraphInput(city), cancellationToken);
    var componentIds = result.GetProperty("components").EnumerateArray()
        .Select(value => value.GetInt32()).ToArray();
    return new ConnectivityResult(componentIds, ReadUnionSteps(result));
}

static UnionStep[] ReadUnionSteps(JsonElement result) => result.GetProperty("unions").EnumerateArray()
    .Select(item => new UnionStep(
        item.GetProperty("from").GetInt32(),
        item.GetProperty("to").GetInt32(),
        item.GetProperty("rootFrom").GetInt32(),
        item.GetProperty("rootTo").GetInt32(),
        item.GetProperty("merged").GetBoolean(),
        item.GetProperty("component").GetInt32()))
    .ToArray();

static async Task<JsonElement> FindRouteAsync(CitySnapshot city, int fromZoneId, int toZoneId, CancellationToken cancellationToken)
{
    var input = new StringBuilder();
    input.Append(city.Zones.Length).Append(' ')
        .Append(city.Roads.Length).Append(' ')
        .Append(fromZoneId).Append(' ')
        .Append(toZoneId).Append(' ');
    AppendRoads(input, city);
    return await RunAlgorithmAsync("route", input.ToString(), cancellationToken);
}

static object DescribeRoute(JsonElement route, CitySnapshot city)
{
    var reachable = route.GetProperty("reachable").GetBoolean();
    var pathIds = route.GetProperty("path").EnumerateArray().Select(value => value.GetInt32()).ToArray();
    var trace = route.TryGetProperty("trace", out var traceElement)
        ? traceElement.EnumerateArray().Select(value => value.GetInt32()).ToArray()
        : Array.Empty<int>();
    return new
    {
        reachable,
        connected = reachable,
        message = reachable ? "Union Find confirmó conexión; Dijkstra calculó la ruta de menor tiempo." : "No existe una ruta vial.",
        minutes = reachable ? route.GetProperty("minutes").GetInt32() : (int?)null,
        path = pathIds.Select(id => city.Zones[id].Name).ToArray(),
        pathIds,
        trace
    };
}

static string GraphInput(CitySnapshot city)
{
    var input = new StringBuilder();
    input.Append(city.Zones.Length).Append(' ').Append(city.Roads.Length).Append(' ');
    AppendRoads(input, city);
    return input.ToString();
}

static void AppendRoads(StringBuilder input, CitySnapshot city)
{
    foreach (var road in city.Roads)
    {
        input.Append(road.From).Append(' ')
            .Append(road.To).Append(' ')
            .Append(road.Minutes).Append(' ');
    }
}

static async Task<JsonElement> RunAlgorithmAsync(string operation, string input, CancellationToken cancellationToken)
{
    var executableName = operation switch
    {
        "components" => "union_find.exe",
        "route" => "dijkstra.exe",
        "coverage" => "binary_search.exe",
        _ => throw new ArgumentOutOfRangeException(nameof(operation), operation, "Algoritmo desconocido.")
    };
    var executable = Path.Combine(AppContext.BaseDirectory, executableName);
    if (!File.Exists(executable))
    {
        throw new FileNotFoundException(
            $"No se encontró el ejecutable '{executableName}' en '{AppContext.BaseDirectory}'. Compila el proyecto con g++ instalado.",
            executable);
    }

    var startInfo = new ProcessStartInfo(executable)
    {
        RedirectStandardInput = true,
        RedirectStandardOutput = true,
        RedirectStandardError = true,
        UseShellExecute = false,
        CreateNoWindow = true
    };

    using var process = new Process { StartInfo = startInfo };
    if (!process.Start())
    {
        throw new InvalidOperationException("No fue posible iniciar el motor C++ de algoritmos.");
    }

    var outputTask = process.StandardOutput.ReadToEndAsync(cancellationToken);
    var errorTask = process.StandardError.ReadToEndAsync(cancellationToken);
    await process.StandardInput.WriteAsync(input.AsMemory(), cancellationToken);
    process.StandardInput.Close();
    await process.WaitForExitAsync(cancellationToken);

    var output = await outputTask;
    var error = await errorTask;
    if (process.ExitCode != 0)
    {
        throw new InvalidOperationException(
            $"El algoritmo C++ '{operation}' terminó con código {process.ExitCode}: {error}");
    }

    using var document = JsonDocument.Parse(output);
    return document.RootElement.Clone();
}

sealed record Zone(int Id, string Name, string Kind, int X, int Y);
sealed record Road(int From, int To, int Minutes);
sealed record Ambulance(int Id, string Name, int ZoneId, bool Available);
sealed record Emergency(int Id, string Type, string Priority, int ZoneId);
sealed record RouteRequest(int FromZoneId, int ToZoneId);
sealed record DispatchRequest(int EmergencyId);
sealed record CoverageRequest(int RequiredCount);
sealed record HypotheticalScenarioRequest(int AmbulanceZoneId, int[] EmergencyZoneIds, int RequiredCount);
sealed record ConnectivityResult(int[] ComponentIds, UnionStep[] Unions);
sealed record UnionStep(int From, int To, int RootFrom, int RootTo, bool Merged, int Component);
sealed record ScenarioRoute(int ZoneId, string ZoneName, bool Connected, int? Minutes, string[] Path, int[] PathIds, int[] Trace);
sealed record CreateZoneRequest(string? Name, string? Kind, int X, int Y);
sealed record CreateRoadRequest(int FromZoneId, int ToZoneId, int Minutes);
sealed record CitySnapshot(Zone[] Zones, Road[] Roads, Ambulance[] Ambulances, Emergency[] Emergencies);
sealed record SavedCity(Zone[] Zones, Road[] Roads, Ambulance[]? Ambulances = null, Emergency[]? Emergencies = null);
sealed record DeleteZoneResult(Zone Zone, int RoadsRemoved, int AmbulancesRemoved, int EmergenciesRemoved);

static class City
{
    private static readonly object Sync = new();
    private static readonly JsonSerializerOptions JsonOptions = new() { WriteIndented = true };
    private static List<Zone> _zones = [];
    private static List<Road> _roads = [];
    private static List<Ambulance> _ambulances = [];
    private static List<Emergency> _emergencies = [];
    private static string _dataPath = string.Empty;

    private static readonly Ambulance[] AmbulanceData =
    [
        new(101, "Ambulancia 01", 0, true),
        new(102, "Ambulancia 02", 6, true),
        new(103, "Ambulancia 03", 4, true)
    ];

    private static readonly Emergency[] EmergencyData =
    [
        new(201, "Accidente vial", "Alta", 2),
        new(202, "Emergencia médica", "Crítica", 7),
        new(203, "Incidente industrial", "Alta", 8),
        new(204, "Atención ciudadana", "Media", 3)
    ];

    public static void Initialize(string contentRoot)
    {
        lock (Sync)
        {
            _dataPath = Path.Combine(contentRoot, "App_Data", "city.json");
            if (File.Exists(_dataPath))
            {
                var saved = JsonSerializer.Deserialize<SavedCity>(File.ReadAllText(_dataPath), JsonOptions)
                    ?? throw new InvalidDataException($"No se pudieron leer los datos guardados en '{_dataPath}'.");
                ValidateSavedCity(saved);
                _zones = saved.Zones.ToList();
                _roads = saved.Roads.ToList();
                _ambulances = (saved.Ambulances ?? AmbulanceData)
                    .Where(item => item.ZoneId < _zones.Count).ToList();
                _emergencies = (saved.Emergencies ?? EmergencyData)
                    .Where(item => item.ZoneId < _zones.Count).ToList();
                return;
            }

            _zones =
            [
                new(0, "Centro", "district", 49, 48),
                new(1, "Norte", "district", 48, 17),
                new(2, "Este", "district", 78, 35),
                new(3, "Sur", "district", 56, 80),
                new(4, "Oeste", "district", 18, 47),
                new(5, "Hospital Central", "hospital", 72, 65),
                new(6, "Hospital Norte", "hospital", 29, 11),
                new(7, "Industrial", "district", 17, 74),
                new(8, "Aeropuerto", "district", 88, 14),
                new(9, "Periferia", "district", 89, 84)
            ];
            _roads =
            [
                new(0, 1, 6), new(0, 2, 7), new(0, 3, 8), new(0, 4, 5),
                new(1, 2, 5), new(1, 6, 7), new(1, 8, 11), new(2, 5, 6),
                new(2, 8, 9), new(3, 5, 5), new(3, 7, 7), new(4, 6, 9),
                new(4, 7, 9)
            ];
            _ambulances = AmbulanceData.ToList();
            _emergencies = EmergencyData.ToList();
        }
    }

    public static CitySnapshot Snapshot()
    {
        lock (Sync)
        {
            return new CitySnapshot(_zones.ToArray(), _roads.ToArray(), _ambulances.ToArray(), _emergencies.ToArray());
        }
    }

    public static bool IsValidZone(CitySnapshot city, int id) => id >= 0 && id < city.Zones.Length;

    public static Zone AddZone(string name, string kind, int x, int y)
    {
        lock (Sync)
        {
            if (_zones.Any(zone => string.Equals(zone.Name, name, StringComparison.OrdinalIgnoreCase)))
            {
                throw new InvalidOperationException("Ya existe una zona con ese nombre.");
            }

            var zone = new Zone(_zones.Count, name, kind, x, y);
            _zones.Add(zone);
            Save();
            return zone;
        }
    }

    public static DeleteZoneResult DeleteZone(int id)
    {
        lock (Sync)
        {
            var deletedZone = _zones[id];
            var roadsBefore = _roads.Count;
            _roads = _roads
                .Where(road => road.From != id && road.To != id)
                .Select(road => road with
                {
                    From = road.From > id ? road.From - 1 : road.From,
                    To = road.To > id ? road.To - 1 : road.To
                })
                .ToList();
            var roadsRemoved = roadsBefore - _roads.Count;

            var ambulancesRemoved = _ambulances.Count(item => item.ZoneId == id);
            _ambulances = _ambulances
                .Where(item => item.ZoneId != id)
                .Select(item => item with { ZoneId = item.ZoneId > id ? item.ZoneId - 1 : item.ZoneId })
                .ToList();
            var emergenciesRemoved = _emergencies.Count(item => item.ZoneId == id);
            _emergencies = _emergencies
                .Where(item => item.ZoneId != id)
                .Select(item => item with { ZoneId = item.ZoneId > id ? item.ZoneId - 1 : item.ZoneId })
                .ToList();
            _zones.RemoveAt(id);
            _zones = _zones.Select((zone, index) => zone with { Id = index }).ToList();
            Save();
            return new DeleteZoneResult(deletedZone, roadsRemoved, ambulancesRemoved, emergenciesRemoved);
        }
    }

    public static (Road Road, bool Updated) AddOrUpdateRoad(int from, int to, int minutes)
    {
        lock (Sync)
        {
            var existing = _roads.FindIndex(road =>
                road.From == from && road.To == to || road.From == to && road.To == from);
            var road = new Road(from, to, minutes);
            if (existing >= 0)
            {
                _roads[existing] = road;
                Save();
                return (road, true);
            }

            _roads.Add(road);
            Save();
            return (road, false);
        }
    }

    private static void Save()
    {
        Directory.CreateDirectory(Path.GetDirectoryName(_dataPath)!);
        var temporaryPath = _dataPath + ".tmp";
        File.WriteAllText(temporaryPath,
            JsonSerializer.Serialize(new SavedCity(_zones.ToArray(), _roads.ToArray(),
                _ambulances.ToArray(), _emergencies.ToArray()), JsonOptions));
        File.Move(temporaryPath, _dataPath, overwrite: true);
    }

    private static void ValidateSavedCity(SavedCity saved)
    {
        if (saved.Zones.Length == 0 ||
            saved.Zones.Select((zone, index) => zone.Id == index &&
                zone.X is >= 2 and <= 98 && zone.Y is >= 2 and <= 98 &&
                zone.Kind is "district" or "hospital").Any(valid => !valid) ||
            saved.Roads.Any(road => road.From < 0 || road.From >= saved.Zones.Length ||
                road.To < 0 || road.To >= saved.Zones.Length || road.From == road.To ||
                road.Minutes is < 1 or > 1440) ||
            saved.Ambulances?.Any(item => item.ZoneId < 0 || item.ZoneId >= saved.Zones.Length) == true ||
            saved.Emergencies?.Any(item => item.ZoneId < 0 || item.ZoneId >= saved.Zones.Length) == true)
        {
            throw new InvalidDataException($"Los datos guardados en '{_dataPath}' no son válidos.");
        }
    }
}

