const elements = {
  status: document.querySelector('#statusText'),
  stats: document.querySelector('#statsGrid'),
  map: document.querySelector('#cityMap'),
  componentSummary: document.querySelector('#componentSummary'),
  components: document.querySelector('#networkComponents'),
  connected: document.querySelector('#connectedZones'),
  scenarioBase: document.querySelector('#scenarioBase'),
  scenarioZones: document.querySelector('#scenarioZones'),
  scenarioRequired: document.querySelector('#scenarioRequired'),
  scenarioButton: document.querySelector('#scenarioButton'),
  scenarioProgress: document.querySelector('#scenarioProgress'),
  scenarioResult: document.querySelector('#scenarioResult'),
  routeFrom: document.querySelector('#routeFrom'),
  routeTo: document.querySelector('#routeTo'),
  routeButton: document.querySelector('#routeButton'),
  routeResult: document.querySelector('#routeResult'),
  emergency: document.querySelector('#emergencySelect'),
  dispatchButton: document.querySelector('#dispatchButton'),
  dispatchResult: document.querySelector('#dispatchResult'),
  required: document.querySelector('#requiredCount'),
  coverageButton: document.querySelector('#coverageButton'),
  coverageResult: document.querySelector('#coverageResult'),
  zoneForm: document.querySelector('#zoneForm'),
  zoneName: document.querySelector('#zoneName'),
  zoneKind: document.querySelector('#zoneKind'),
  zoneX: document.querySelector('#zoneX'),
  zoneY: document.querySelector('#zoneY'),
  placeZoneButton: document.querySelector('#placeZoneButton'),
  placementStatus: document.querySelector('#placementStatus'),
  saveZoneButton: document.querySelector('#saveZoneButton'),
  roadForm: document.querySelector('#roadForm'),
  roadFrom: document.querySelector('#roadFrom'),
  roadTo: document.querySelector('#roadTo'),
  roadMinutes: document.querySelector('#roadMinutes'),
  saveRoadButton: document.querySelector('#saveRoadButton'),
  roadList: document.querySelector('#roadList'),
  zoneList: document.querySelector('#zoneList')
};

let city;
let highlightedPath = [];
let unionEdges = [];
let currentUnionStep = null;
let unionSelectedNodes = new Set();
let placingZone = false;
let previewPosition = null;
let unionSourceComponent = null;

async function requestJson(url, options = {}) {
  const response = await fetch(url, {
    headers: { 'Content-Type': 'application/json' },
    ...options
  });
  const payload = await response.json();
  if (!response.ok) {
    throw new Error(payload.message || 'No se pudo completar la solicitud.');
  }
  return payload;
}

function setBusy(button, busy, label) {
  button.disabled = busy;
  button.dataset.originalLabel ??= button.innerHTML;
  button.innerHTML = busy ? `${label} <span>…</span>` : button.dataset.originalLabel;
}

function showError(container, error) {
  container.innerHTML = `<span class="result-error">${escapeHtml(error.message)}</span>`;
}

function escapeHtml(value) {
  return String(value).replace(/[&<>"']/g, character => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  })[character]);
}

function fillSelect(select, options, selectedId) {
  select.replaceChildren(...options.map(item => {
    const option = document.createElement('option');
    option.value = item.id;
    option.textContent = item.label;
    if (item.id === selectedId) option.selected = true;
    return option;
  }));
}

function getLargestComponentId() {
  const sizes = new Map();
  for (const componentId of city.componentIds) {
    sizes.set(componentId, (sizes.get(componentId) || 0) + 1);
  }
  return [...sizes.entries()].sort((first, second) => second[1] - first[1])[0]?.[0] ?? 0;
}

function renderStats() {
  const available = city.ambulances.filter(item => item.available).length;
  const largestComponentId = getLargestComponentId();
  const connectedCount = city.componentIds.filter(id => id === largestComponentId).length;
  const incidents = city.emergencies.length;
  const stats = [
    { label: 'Ambulancias disponibles', number: available, note: `de ${city.ambulances.length} unidades`, icon: '✳', tone: 'teal' },
    { label: 'Emergencias activas', number: incidents, note: 'pendientes de asignación', icon: '⌁', tone: 'rose' },
    { label: 'Zonas en la red principal', number: connectedCount, note: `en ${city.componentCount} componentes viales`, icon: '⌖', tone: 'blue' },
    { label: 'Tiempo de respuesta', number: '—', note: 'calcula un escenario abajo', icon: '◷', tone: 'orange' }
  ];
  elements.stats.innerHTML = stats.map(stat => `<article class="stat-card"><div><div class="stat-label">${stat.label}</div><div class="stat-number">${stat.number}</div><div class="stat-note">${stat.note}</div></div><span class="stat-icon tone-${stat.tone}">${stat.icon}</span></article>`).join('');
}

function renderMap() {
  const canvas = elements.map.getBoundingClientRect();
  const aspectRatio = canvas.width > 0 && canvas.height > 0 ? canvas.width / canvas.height : 1;
  const mapX = value => value * aspectRatio;
  elements.map.setAttribute('viewBox', `0 0 ${100 * aspectRatio} 100`);
  const pathEdges = new Set();
  for (let index = 1; index < highlightedPath.length; index++) {
    pathEdges.add(edgeKey(highlightedPath[index - 1], highlightedPath[index]));
  }
  const unionEdgeClasses = new Map(unionEdges.map(item => [
    edgeKey(item.from, item.to),
    item.component === unionSourceComponent ? 'union-source' : 'union-target'
  ]));
  const activeUnionKey = currentUnionStep ? edgeKey(currentUnionStep.from, currentUnionStep.to) : null;
  const ambulanceZones = new Set(city.ambulances.filter(item => item.available).map(item => item.zoneId));
  const connectedComponent = getLargestComponentId();
  const roads = city.roads.map(road => {
    const from = city.zones[road.from];
    const to = city.zones[road.to];
    const key = edgeKey(road.from, road.to);
    const selected = pathEdges.has(key);
    const unionClass = unionEdgeClasses.get(key);
    const activeClass = key === activeUnionKey
      ? currentUnionStep.merged ? ' union-active-merge' : ' union-active-skip'
      : '';
    const x = mapX((from.x + to.x) / 2);
    const y = (from.y + to.y) / 2;
    return `<g><line class="road${selected ? ' route-road' : ''}${unionClass ? ` union-edge ${unionClass}` : ''}${activeClass}" x1="${mapX(from.x)}" y1="${from.y}" x2="${mapX(to.x)}" y2="${to.y}"><title>${escapeHtml(from.name)} a ${escapeHtml(to.name)}: ${road.minutes} min</title></line><text class="road-label" x="${x}" y="${y - 1}">${road.minutes}m</text></g>`;
  }).join('');
  const nodes = city.zones.map(zone => {
    const isHospital = zone.kind === 'hospital';
    const isolated = city.componentIds[zone.id] !== connectedComponent;
    const isAmbulance = ambulanceZones.has(zone.id);
    const classes = ['zone-point', isHospital ? 'hospital' : 'district', isAmbulance ? 'ambulance-zone' : '', isolated ? 'isolated' : ''].filter(Boolean).join(' ');
    const selectedForUnion = unionSelectedNodes.has(zone.id);
    const isCurrentRootFrom = currentUnionStep?.rootFrom === zone.id;
    const isCurrentRootTo = currentUnionStep?.rootTo === zone.id;
    const labelY = zone.y < 24 ? zone.y + 6 : zone.y - 5;
    const label = isHospital ? zone.name.replace('Hospital ', 'Hosp. ') : zone.name;
    const x = mapX(zone.x);
    return `<g class="${highlightedPath.includes(zone.id) ? 'route-point' : ''}${selectedForUnion ? ' union-selected' : ''}${isCurrentRootFrom ? ' union-root-from' : ''}${isCurrentRootTo ? ' union-root-to' : ''}"><circle class="${classes}" cx="${x}" cy="${zone.y}" r="${isHospital ? 3.1 : 2.65}"><title>${escapeHtml(zone.name)}${isolated ? ' · sin conexión' : ''}</title></circle>${isHospital ? `<path class="zone-cross" d="M${x - .9} ${zone.y}h1.8m-.9-.9v1.8"/>` : ''}<text class="zone-label" x="${x}" y="${labelY}">${escapeHtml(label)}</text></g>`;
  }).join('');
  const preview = previewPosition
    ? `<g class="preview-point"><circle cx="${mapX(previewPosition.x)}" cy="${previewPosition.y}" r="3.5"/><text x="${mapX(previewPosition.x)}" y="${previewPosition.y - 5}">Nueva ubicación</text></g>`
    : '';
  elements.map.innerHTML = roads + nodes + preview;
  elements.map.classList.toggle('placing-zone', placingZone);
}

function edgeKey(first, second) {
  return first < second ? `${first}:${second}` : `${second}:${first}`;
}

const pause = milliseconds => new Promise(resolve => setTimeout(resolve, milliseconds));

async function animateUnionConnections(steps, componentIds, progressElement, sourceId, targetIds) {
  unionEdges = [];
  currentUnionStep = null;
  highlightedPath = [];
  unionSelectedNodes = new Set([sourceId, ...targetIds]);
  unionSourceComponent = componentIds[sourceId];

  for (const step of steps) {
    currentUnionStep = step;
    renderMap();
    const from = city.zones[step.from].name;
    const to = city.zones[step.to].name;
    const rootFrom = city.zones[step.rootFrom].name;
    const rootTo = city.zones[step.rootTo].name;
    progressElement.textContent = step.merged
      ? `Union Find · buscar(${from}) = ${rootFrom}; buscar(${to}) = ${rootTo}. Unir ambos representantes.`
      : `Union Find · buscar(${from}) y buscar(${to}) devuelven ${rootFrom}; ya estaban conectadas, no se unen.`;
    await pause(380);
    if (step.merged) unionEdges.push(step);
    currentUnionStep = null;
    renderMap();
  }

  const connectedTargets = targetIds.filter(id => componentIds[id] === componentIds[sourceId]);
  progressElement.textContent = connectedTargets.length === targetIds.length
    ? `Union Find · fin: las ${targetIds.length} zonas están en el mismo componente (${componentIds[sourceId] + 1}).`
    : `Union Find · fin: ${connectedTargets.length} de ${targetIds.length} zonas están conectadas con la base.`;
}

async function animateDijkstraTrace(trace, finalPath) {
  unionEdges = [];
  currentUnionStep = null;
  unionSelectedNodes.clear();
  highlightedPath = [];
  for (const zoneId of trace) {
    highlightedPath.push(zoneId);
    renderMap();
    await pause(260);
  }
  highlightedPath = finalPath;
  renderMap();
}

function renderNetwork() {
  const largestComponentId = getLargestComponentId();
  const largestSize = city.componentIds.filter(id => id === largestComponentId).length;
  const isolatedCount = city.zones.length - largestSize;
  elements.components.textContent = city.componentCount;
  elements.connected.textContent = city.componentCount === 1
    ? `${city.zones.length} zonas · una red conectada`
    : `${largestSize} en la red principal · ${isolatedCount} fuera de ella`;
  elements.componentSummary.textContent = city.componentCount === 1
    ? 'Toda la ciudad está conectada'
    : `${city.componentCount} componentes · ${isolatedCount} zonas fuera de la red principal`;
}

function resolvePreviousZoneId(previousId, previousZoneNames) {
  const previousName = previousZoneNames.get(previousId);
  if (previousName) {
    return city.zones.find(zone => zone.name === previousName)?.id ?? null;
  }
  return city.zones.some(zone => zone.id === previousId) ? previousId : null;
}

function setInitialSelects(previousZoneNames = new Map()) {
  const previousFrom = resolvePreviousZoneId(Number(elements.routeFrom.value), previousZoneNames);
  const previousTo = resolvePreviousZoneId(Number(elements.routeTo.value), previousZoneNames);
  const previousEmergency = Number(elements.emergency.value);
  const previousRoadFrom = resolvePreviousZoneId(Number(elements.roadFrom.value), previousZoneNames);
  const previousRoadTo = resolvePreviousZoneId(Number(elements.roadTo.value), previousZoneNames);
  fillSelect(elements.routeFrom, city.zones.map(zone => ({ id: zone.id, label: zone.name })),
    previousFrom ?? 0);
  fillSelect(elements.routeTo, city.zones.map(zone => ({ id: zone.id, label: zone.name })),
    previousTo ?? Math.min(5, city.zones.length - 1));
  fillSelect(elements.roadFrom, city.zones.map(zone => ({ id: zone.id, label: zone.name })),
    previousRoadFrom ?? 0);
  fillSelect(elements.roadTo, city.zones.map(zone => ({ id: zone.id, label: zone.name })),
    previousRoadTo ?? Math.min(1, city.zones.length - 1));
  fillSelect(elements.emergency, city.emergencies.map(item => ({
    id: item.id,
    label: `${item.type} · ${city.zones[item.zoneId].name}`
  })), city.emergencies.some(item => item.id === previousEmergency) ? previousEmergency : city.emergencies[0]?.id);

  const previousBase = resolvePreviousZoneId(Number(elements.scenarioBase.value), previousZoneNames);
  fillSelect(elements.scenarioBase, city.zones.map(zone => ({ id: zone.id, label: zone.name })),
    previousBase ?? (city.zones.some(zone => zone.id === 6) ? 6 : 0));
  const previouslySelected = new Set([...elements.scenarioZones.querySelectorAll('input:checked')]
    .map(input => resolvePreviousZoneId(Number(input.value), previousZoneNames))
    .filter(id => id !== null));
  const suggestedNames = ['Industrial', 'Aeropuerto', 'Sur'];
  const suggestedIds = city.zones.filter(zone => suggestedNames.includes(zone.name)).map(zone => zone.id);
  const selectedIds = previouslySelected.size > 0
    ? previouslySelected
    : new Set(suggestedIds.length > 0 ? suggestedIds : city.zones.filter(zone => zone.kind !== 'hospital').slice(0, 3).map(zone => zone.id));
  elements.scenarioZones.innerHTML = city.zones.map(zone =>
    `<label class="scenario-check"><input type="checkbox" value="${zone.id}"${selectedIds.has(zone.id) ? ' checked' : ''}><span>${escapeHtml(zone.name)}</span></label>`
  ).join('');
  updateScenarioCounts();

  elements.required.innerHTML = city.emergencies.map((_, index) => {
    const count = index + 1;
    return `<option value="${count}"${count === Math.min(3, city.emergencies.length) ? ' selected' : ''}>${count} ${count === 1 ? 'emergencia' : 'emergencias'}</option>`;
  }).join('');
  elements.saveRoadButton.disabled = city.zones.length < 2;
  elements.scenarioButton.disabled = city.zones.length < 2 || selectedIds.size === 0;
  elements.roadList.innerHTML = city.roads.map(road =>
    `<span>${escapeHtml(city.zones[road.from].name)} ↔ ${escapeHtml(city.zones[road.to].name)} <b>${road.minutes} min</b></span>`
  ).join('');
  renderZoneList();
}

async function calculateRoute() {
  setBusy(elements.routeButton, true, 'Buscando ruta');
  try {
    const fromZoneId = Number(elements.routeFrom.value);
    const toZoneId = Number(elements.routeTo.value);
    const response = await requestJson('/api/route', {
      method: 'POST',
      body: JSON.stringify({ fromZoneId, toZoneId })
    });
    const result = response.route;
    elements.routeResult.innerHTML = '<div class="result-title">Comprobando conectividad con Union Find…</div>';
    await animateUnionConnections(response.unionSteps, city.componentIds, elements.routeResult, fromZoneId, [toZoneId]);
    if (!result.reachable) {
      highlightedPath = [];
      elements.routeResult.innerHTML = `<span class="result-error">${escapeHtml(result.message || 'No existe una ruta disponible entre esas zonas.')}</span>`;
    } else {
      elements.routeResult.innerHTML = `<div class="result-title">Dijkstra: ${result.minutes} minutos</div><div class="result-meta">Union Find confirmó conexión. Animando las zonas que evalúa Dijkstra…</div>`;
      await animateDijkstraTrace(result.trace, result.pathIds);
      elements.routeResult.innerHTML = `<div class="result-title">${result.minutes} minutos estimados</div><div class="result-meta">${escapeHtml(result.message)} ${result.path.length - 1} tramos · recorrido de menor tiempo</div><div class="result-path">${result.path.map(escapeHtml).join(' <span>→</span> ')}</div><div class="trace-line">Zonas visitadas: ${result.trace.map(id => escapeHtml(city.zones[id].name)).join(' → ')}</div>`;
    }
    renderMap();
  } catch (error) {
    showError(elements.routeResult, error);
  } finally {
    setBusy(elements.routeButton, false, 'Buscando ruta');
  }
}

async function dispatchAmbulance() {
  setBusy(elements.dispatchButton, true, 'Asignando unidad');
  try {
    const result = await requestJson('/api/dispatch', {
      method: 'POST',
      body: JSON.stringify({ emergencyId: Number(elements.emergency.value) })
    });
    await animateDijkstraTrace(result.response.trace, result.response.pathIds);
    const hospitalDetails = result.hospital
      ? `<div class="result-meta">Hospital recomendado: <strong>${escapeHtml(result.hospital.name)}</strong>${result.transport ? ` · ${result.transport.minutes} min desde la emergencia` : ''}</div>`
      : '<div class="result-meta">No hay un hospital conectado desde esta zona.</div>';
    elements.dispatchResult.innerHTML = `<div class="result-title">Simulación: ${escapeHtml(result.ambulance.name)} · ${result.response.minutes} min</div><div class="result-meta">${escapeHtml(result.emergency.type)} en ${escapeHtml(city.zones[result.emergency.zoneId].name)}</div><div class="result-path">${result.response.path.map(escapeHtml).join(' → ')}</div>${hospitalDetails}<div class="trace-line">Prueba académica: esta simulación no modifica la disponibilidad.</div>`;
    renderMap();
  } catch (error) {
    showError(elements.dispatchResult, error);
  } finally {
    setBusy(elements.dispatchButton, false, 'Asignando unidad');
  }
}

async function calculateCoverage() {
  setBusy(elements.coverageButton, true, 'Evaluando escenarios');
  try {
    const result = await requestJson('/api/coverage', {
      method: 'POST',
      body: JSON.stringify({ requiredCount: Number(elements.required.value) })
    });
    if (!result.possible) {
      elements.coverageResult.innerHTML = '<span class="result-error">No es posible cubrir esa cantidad: hay emergencias sin una ambulancia conectada.</span>';
      return;
    }
    for (const step of result.binarySteps || []) {
      renderBinaryStep(elements.coverageResult, step, result.responseTimes, result.requiredCount);
      await pause(750);
    }
    elements.coverageResult.innerHTML = `<div class="result-title">Límite mínimo encontrado: ${result.minimumMaximumMinutes} min</div><div class="result-meta">La búsqueda terminó: ${result.requiredCount} emergencias quedan dentro del tiempo máximo.</div><div class="coverage-times">${result.responseTimes.map(item => `<span class="${item.minutes >= 0 && item.minutes <= result.minimumMaximumMinutes ? 'covered' : ''}">${escapeHtml(item.zoneName)} · ${item.minutes < 0 ? 'sin ruta' : `${item.minutes} min`}</span>`).join('')}</div>`;
  } catch (error) {
    showError(elements.coverageResult, error);
  } finally {
    setBusy(elements.coverageButton, false, 'Evaluando escenarios');
  }
}

function renderBinaryStep(container, step, responseTimes, requiredCount) {
  const finiteTimes = responseTimes.filter(item => item.minutes >= 0);
  const scaleMaximum = Math.max(step.high, ...finiteTimes.map(item => item.minutes), 1);
  const rangeStart = step.low / scaleMaximum * 100;
  const rangeWidth = Math.max((step.high - step.low) / scaleMaximum * 100, 1);
  const middlePosition = step.middle / scaleMaximum * 100;
  const distanceMarkers = responseTimes.map(item => {
    const reachable = item.minutes >= 0;
    const covered = reachable && item.minutes <= step.middle;
    return `<span class="binary-chip${covered ? ' is-covered' : ''}${reachable ? '' : ' is-unreachable'}"><i></i>${escapeHtml(item.zoneName)} · ${reachable ? `${item.minutes} min` : 'sin ruta'}</span>`;
  }).join('');

  container.innerHTML = `<div class="binary-step-heading"><strong>Probando ${step.middle} min</strong><span>Rango [${step.low}, ${step.high}]</span></div><div class="binary-track" aria-label="Intervalo actual de búsqueda binaria"><span class="binary-range" style="left:${rangeStart}%;width:${rangeWidth}%"></span><span class="binary-needle" style="left:${middlePosition}%"></span></div><div class="binary-step-answer">${step.coveredCount} de ${finiteTimes.length} zonas alcanzables cumplen el límite; se requieren ${requiredCount} de ${responseTimes.length}. ${step.feasible ? 'Factible: se prueba un límite menor.' : 'Insuficiente: se prueba un límite mayor.'}</div><div class="binary-chips">${distanceMarkers}</div>`;
}

function updateScenarioCounts() {
  const selectedCount = elements.scenarioZones.querySelectorAll('input:checked').length;
  const previousRequired = Number(elements.scenarioRequired.value);
  elements.scenarioRequired.innerHTML = Array.from({ length: selectedCount }, (_, index) => {
    const count = index + 1;
    return `<option value="${count}"${count === Math.min(previousRequired || 2, selectedCount) ? ' selected' : ''}>${count} ${count === 1 ? 'zona' : 'zonas'}</option>`;
  }).join('');
  elements.scenarioButton.disabled = selectedCount === 0 || city?.zones.length < 2;
}

async function runHypotheticalScenario() {
  const emergencyZoneIds = [...elements.scenarioZones.querySelectorAll('input:checked')]
    .map(input => Number(input.value));
  if (emergencyZoneIds.length === 0) {
    elements.scenarioProgress.textContent = 'Selecciona al menos una zona de emergencia.';
    return;
  }

  setBusy(elements.scenarioButton, true, 'Simulando');
  elements.scenarioResult.innerHTML = '';
  try {
    const scenario = await requestJson('/api/scenario', {
      method: 'POST',
      body: JSON.stringify({
        ambulanceZoneId: Number(elements.scenarioBase.value),
        emergencyZoneIds,
        requiredCount: Number(elements.scenarioRequired.value)
      })
    });

    const components = city.componentIds;
    await animateUnionConnections(scenario.unionSteps, components, elements.scenarioProgress,
      scenario.ambulanceZoneId, emergencyZoneIds);

    const reachableRoutes = scenario.routes.filter(route => route.connected);
    const fastestRoute = [...reachableRoutes].sort((first, second) => first.minutes - second.minutes)[0];
    if (fastestRoute) {
      elements.scenarioProgress.textContent = `Dijkstra: buscando ruta desde ${scenario.ambulanceZoneName} hasta ${fastestRoute.zoneName}…`;
      await animateDijkstraTrace(fastestRoute.trace, fastestRoute.pathIds);
    }

    const scenarioTimes = scenario.routes.map(route => ({
      zoneId: route.zoneId,
      zoneName: route.zoneName,
      minutes: route.connected ? route.minutes : -1
    }));
    for (const step of scenario.binarySteps || []) {
      elements.scenarioProgress.textContent = 'Búsqueda binaria · comparar los tiempos mínimos con el límite probado.';
      renderBinaryStep(elements.scenarioResult, step, scenarioTimes, scenario.requiredCount);
      await pause(750);
    }
    if (!scenario.possible) {
      elements.scenarioProgress.textContent = `Búsqueda binaria · imposible: solo ${scenarioTimes.filter(item => item.minutes >= 0).length} de ${scenarioTimes.length} zonas se alcanzan desde la base.`;
    } else if (scenario.binarySteps.length === 0) {
      elements.scenarioProgress.textContent = `Búsqueda binaria · el límite mínimo ya es ${scenario.minimumMaximumMinutes} min.`;
    }

    const routeDetails = scenario.routes.map(route => route.connected
      ? `<li><strong>${escapeHtml(route.zoneName)}:</strong> ${route.minutes} min · ${route.path.map(escapeHtml).join(' → ')}</li>`
      : `<li><strong>${escapeHtml(route.zoneName)}:</strong> no conectada a la base según Union Find.</li>`
    ).join('');
    const coverageText = scenario.possible
      ? `<div class="scenario-answer">Tiempo máximo mínimo: <strong>${scenario.minimumMaximumMinutes} min</strong></div><p>Al menos ${scenario.requiredCount} zonas seleccionadas están a ese tiempo o menos de la base.</p>`
      : `<div class="scenario-answer scenario-unreachable">No se puede cubrir ${scenario.requiredCount} zonas con las conexiones actuales.</div>`;
    elements.scenarioResult.innerHTML = `${coverageText}<ol>${routeDetails}</ol><small>La búsqueda cuenta zonas alcanzables desde la base; no representa viajes secuenciales de una misma ambulancia.</small>`;
  } catch (error) {
    elements.scenarioProgress.textContent = 'No se pudo completar el escenario.';
    elements.scenarioResult.innerHTML = `<span class="result-error">${escapeHtml(error.message)}</span>`;
  } finally {
    setBusy(elements.scenarioButton, false, 'Simulando escenario');
  }
}

async function refreshCity(animate = false) {
  const previousZoneNames = new Map((city?.zones || []).map(zone => [zone.id, zone.name]));
  city = await requestJson('/api/city');
  elements.status.textContent = 'Sistema operativo · cambios guardados';
  renderStats();
  renderNetwork();
  setInitialSelects(previousZoneNames);
  renderMap();
  elements.routeButton.disabled = city.zones.length < 2;
  elements.dispatchButton.disabled = city.emergencies.length === 0;
  elements.coverageButton.disabled = city.emergencies.length === 0;
  if (animate) {
    unionEdges = [];
    currentUnionStep = null;
    unionSelectedNodes.clear();
    highlightedPath = [];
    renderMap();
  }
}

async function start() {
  try {
    await refreshCity(true);
  } catch (error) {
    elements.status.textContent = 'Error de conexión';
    elements.componentSummary.textContent = 'No se pudo cargar la ciudad';
    elements.routeResult.innerHTML = `<span class="result-error">${escapeHtml(error.message)}</span>`;
    elements.dispatchResult.innerHTML = `<span class="result-error">${escapeHtml(error.message)}</span>`;
    elements.coverageResult.innerHTML = `<span class="result-error">${escapeHtml(error.message)}</span>`;
  }
}

async function saveZone(event) {
  event.preventDefault();
  if (!elements.zoneForm.reportValidity()) return;
  if (elements.zoneX.value === '' || elements.zoneY.value === '') {
    elements.placementStatus.textContent = 'Selecciona primero el punto de la nueva ubicación en el mapa.';
    elements.placementStatus.classList.add('result-error');
    return;
  }

  elements.saveZoneButton.disabled = true;
  try {
    const zone = await requestJson('/api/zones', {
      method: 'POST',
      body: JSON.stringify({
        name: elements.zoneName.value.trim(),
        kind: elements.zoneKind.value,
        x: Number(elements.zoneX.value),
        y: Number(elements.zoneY.value)
      })
    });
    elements.zoneForm.reset();
    elements.zoneX.value = '';
    elements.zoneY.value = '';
    previewPosition = null;
    placingZone = false;
    elements.placementStatus.classList.remove('result-error');
    elements.placementStatus.textContent = `Ubicación "${zone.name}" guardada. Ahora puedes conectarla con otra zona.`;
    await refreshCity();
  } catch (error) {
    elements.placementStatus.textContent = error.message;
    elements.placementStatus.classList.add('result-error');
  } finally {
    elements.saveZoneButton.disabled = elements.zoneX.value === '' || elements.zoneY.value === '';
  }
}

function renderZoneList() {
  elements.zoneList.innerHTML = city.zones.map(zone => {
    const roadCount = city.roads.filter(road => road.from === zone.id || road.to === zone.id).length;
    const kind = zone.kind === 'hospital' ? 'Hospital' : 'Zona';
    return `<div class="managed-zone"><div class="managed-zone-info"><strong>${escapeHtml(zone.name)}</strong><small>${kind} · ${roadCount} ${roadCount === 1 ? 'vía' : 'vías'}</small></div><button class="delete-zone-button" type="button" data-zone-id="${zone.id}" aria-label="Eliminar ${escapeHtml(zone.name)}" title="Eliminar ubicación"${city.zones.length <= 1 ? ' disabled' : ''}>Eliminar</button></div>`;
  }).join('');
}

async function deleteZone(button) {
  const zoneId = Number(button.dataset.zoneId);
  const zone = city.zones[zoneId];
  if (!zone) return;

  const roadCount = city.roads.filter(road => road.from === zoneId || road.to === zoneId).length;
  const ambulanceCount = city.ambulances.filter(item => item.zoneId === zoneId).length;
  const emergencyCount = city.emergencies.filter(item => item.zoneId === zoneId).length;
  const details = [
    `${roadCount} ${roadCount === 1 ? 'vía conectada' : 'vías conectadas'}`,
    ambulanceCount ? `${ambulanceCount} ambulancia(s)` : null,
    emergencyCount ? `${emergencyCount} emergencia(s)` : null
  ].filter(Boolean).join(', ');
  const consequence = details ? ` También se eliminarán ${details}.` : '';
  if (!window.confirm(`¿Eliminar "${zone.name}" del mapa?${consequence} Esta acción no se puede deshacer.`)) return;

  button.disabled = true;
  try {
    const result = await requestJson(`/api/zones/${zoneId}`, { method: 'DELETE' });
    highlightedPath = [];
    unionEdges = [];
    currentUnionStep = null;
    unionSelectedNodes.clear();
    elements.scenarioResult.innerHTML = '';
    elements.scenarioProgress.textContent = 'Al ejecutar: Union Find → Dijkstra → búsqueda binaria.';
    elements.dispatchResult.innerHTML = '<span class="result-placeholder">Se mostrará la ambulancia más cercana y su ruta estimada.</span>';
    elements.coverageResult.innerHTML = '<span class="result-placeholder">El umbral mínimo y los tiempos estimados aparecerán aquí.</span>';
    elements.routeResult.innerHTML = `<div class="result-title">Ubicación eliminada</div><div class="result-meta">${escapeHtml(result.zone.name)} · ${result.roadsRemoved} vías retiradas${result.ambulancesRemoved ? ` · ${result.ambulancesRemoved} ambulancia(s) retirada(s)` : ''}${result.emergenciesRemoved ? ` · ${result.emergenciesRemoved} emergencia(s) retirada(s)` : ''}. Los IDs restantes se actualizaron.</div>`;
    await refreshCity(true);
  } catch (error) {
    showError(elements.routeResult, error);
    button.disabled = false;
  }
}

async function saveRoad(event) {
  event.preventDefault();
  if (!elements.roadForm.reportValidity()) return;
  setBusy(elements.saveRoadButton, true, 'Guardando vía');
  try {
    const result = await requestJson('/api/roads', {
      method: 'POST',
      body: JSON.stringify({
        fromZoneId: Number(elements.roadFrom.value),
        toZoneId: Number(elements.roadTo.value),
        minutes: Number(elements.roadMinutes.value)
      })
    });
    elements.dispatchResult.innerHTML = '<span class="result-placeholder">La asignación y el tiempo de llegada aparecerán aquí.</span>';
    elements.routeResult.innerHTML = `<div class="result-title">${result.updated ? 'Tiempo de vía actualizado' : 'Nueva vía agregada'}</div><div class="result-meta">${escapeHtml(city.zones[result.road.from].name)} ↔ ${escapeHtml(city.zones[result.road.to].name)} · ${result.road.minutes} minutos</div>`;
    highlightedPath = [];
    await refreshCity(true);
  } catch (error) {
    elements.routeResult.innerHTML = `<span class="result-error">${escapeHtml(error.message)}</span>`;
  } finally {
    setBusy(elements.saveRoadButton, false, 'Guardando vía');
    elements.saveRoadButton.disabled = city.zones.length < 2;
  }
}

elements.map.addEventListener('click', event => {
  if (!placingZone || !city) return;
  const bounds = elements.map.getBoundingClientRect();
  const x = Math.round(Math.max(2, Math.min(98, (event.clientX - bounds.left) / bounds.width * 100)));
  const y = Math.round(Math.max(2, Math.min(98, (event.clientY - bounds.top) / bounds.height * 100)));
  previewPosition = { x, y };
  elements.zoneX.value = x;
  elements.zoneY.value = y;
  elements.saveZoneButton.disabled = false;
  elements.placementStatus.classList.remove('result-error');
  elements.placementStatus.textContent = `Punto seleccionado: ${x}% horizontal, ${y}% vertical. Guarda para añadirlo.`;
  placingZone = false;
  renderMap();
});

elements.placeZoneButton.addEventListener('click', () => {
  placingZone = true;
  previewPosition = null;
  elements.zoneX.value = '';
  elements.zoneY.value = '';
  elements.saveZoneButton.disabled = true;
  elements.placementStatus.classList.remove('result-error');
  elements.placementStatus.textContent = 'Haz clic en el mapa donde quieres colocar la ubicación.';
  renderMap();
});

elements.zoneForm.addEventListener('submit', saveZone);
elements.roadForm.addEventListener('submit', saveRoad);
elements.scenarioZones.addEventListener('change', updateScenarioCounts);
elements.zoneList.addEventListener('click', event => {
  const button = event.target.closest('.delete-zone-button');
  if (button && !button.disabled) deleteZone(button);
});
elements.scenarioButton.addEventListener('click', runHypotheticalScenario);
elements.routeButton.addEventListener('click', calculateRoute);
elements.dispatchButton.addEventListener('click', dispatchAmbulance);
elements.coverageButton.addEventListener('click', calculateCoverage);
window.addEventListener('resize', () => { if (city) renderMap(); });
start();
