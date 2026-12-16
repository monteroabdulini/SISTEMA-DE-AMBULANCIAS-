#include <algorithm>
#include <functional>
#include <iostream>
#include <limits>
#include <queue>
#include <tuple>
#include <vector>

using namespace std;

struct Via {
	int destino;
	int minutos;
};

int main() {
	int zonas, vias, cantidadAmbulancias, cantidadEmergencias, necesarias;
	if (!(cin >> zonas >> vias >> cantidadAmbulancias >> cantidadEmergencias >> necesarias) ||
		zonas <= 0 || vias < 0 || cantidadAmbulancias <= 0 || cantidadEmergencias <= 0 ||
		necesarias < 1 || necesarias > cantidadEmergencias) {
		cerr << "Datos invalidos para busqueda binaria.\n";
		return 1;
	}

	vector<int> ambulancias(cantidadAmbulancias);
	vector<int> emergencias(cantidadEmergencias);

	for (int& zona : ambulancias) {
		cin >> zona;
		if (!cin || zona < 0 || zona >= zonas) {
			cerr << "Ubicacion de ambulancia invalida.\n";
			return 1;
		}
	}
	for (int& zona : emergencias) {
		cin >> zona;
		if (!cin || zona < 0 || zona >= zonas) {
			cerr << "Ubicacion de emergencia invalida.\n";
			return 1;
		}
	}

	vector<vector<Via>> grafo(zonas);
	for (int i = 0; i < vias; i++) {
		int desde, hasta, minutos;
		cin >> desde >> hasta >> minutos;
		if (!cin || desde < 0 || desde >= zonas || hasta < 0 || hasta >= zonas || minutos <= 0) {
			cerr << "Via invalida.\n";
			return 1;
		}
		grafo[desde].push_back({hasta, minutos});
		grafo[hasta].push_back({desde, minutos});
	}

	const long long infinito = numeric_limits<long long>::max();
	vector<long long> distancia(zonas, infinito);
	priority_queue<pair<long long, int>, vector<pair<long long, int>>, greater<pair<long long, int>>> pendientes;

	for (int zona : ambulancias) {
		if (distancia[zona] != 0) {
			distancia[zona] = 0;
			pendientes.push({0, zona});
		}
	}

	while (!pendientes.empty()) {
		long long tiempo = pendientes.top().first;
		int actual = pendientes.top().second;
		pendientes.pop();

		if (tiempo != distancia[actual]) continue;

		for (Via via : grafo[actual]) {
			long long nuevoTiempo = tiempo + via.minutos;
			if (nuevoTiempo < distancia[via.destino]) {
				distancia[via.destino] = nuevoTiempo;
				pendientes.push({nuevoTiempo, via.destino});
			}
		}
	}

	vector<pair<int, long long>> tiemposEmergencias;
	int alcanzables = 0;
	long long mayorTiempo = 0;

	for (int zona : emergencias) {
		tiemposEmergencias.push_back({zona, distancia[zona]});
		if (distancia[zona] != infinito) {
			alcanzables++;
			mayorTiempo = max(mayorTiempo, distancia[zona]);
		}
	}

	cout << "{\"possible\":" << (alcanzables >= necesarias ? "true" : "false");
	if (alcanzables >= necesarias) {
		long long izquierda = 0;
		long long derecha = mayorTiempo;
		vector<tuple<long long, long long, long long, bool, int>> pasos;

		while (izquierda < derecha) {
			long long medio = izquierda + (derecha - izquierda) / 2;
			int atendibles = 0;

			for (auto emergencia : tiemposEmergencias) {
				if (emergencia.second != infinito && emergencia.second <= medio) {
					atendibles++;
				}
			}

			bool factible = atendibles >= necesarias;
			pasos.push_back({izquierda, derecha, medio, factible, atendibles});
			if (factible) {
				derecha = medio;
			} else {
				izquierda = medio + 1;
			}
		}

		cout << ",\"minutes\":" << izquierda << ",\"binarySteps\":[";
		for (int i = 0; i < static_cast<int>(pasos.size()); i++) {
			if (i > 0) cout << ',';
			long long inicio, fin, medio;
			bool factible;
			int atendibles;
			tie(inicio, fin, medio, factible, atendibles) = pasos[i];
			cout << "{\"low\":" << inicio << ",\"high\":" << fin
				 << ",\"middle\":" << medio << ",\"feasible\":"
				 << (factible ? "true" : "false")
				 << ",\"coveredCount\":" << atendibles << '}';
		}
		cout << ']';
	}

	cout << ",\"responses\":[";
	for (int i = 0; i < static_cast<int>(tiemposEmergencias.size()); i++) {
		if (i > 0) cout << ',';
		cout << "{\"zoneId\":" << tiemposEmergencias[i].first << ",\"minutes\":";
		if (tiemposEmergencias[i].second == infinito) {
			cout << -1;
		} else {
			cout << tiemposEmergencias[i].second;
		}
		cout << '}';
	}
	cout << "]}";
	return 0;
}
