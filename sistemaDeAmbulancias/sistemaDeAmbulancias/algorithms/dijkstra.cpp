#include <algorithm>
#include <functional>
#include <iostream>
#include <limits>
#include <queue>
#include <vector>

using namespace std;

struct Via {
	int destino;
	int minutos;
};

int main() {
	int zonas, vias, origen, destino;
	if (!(cin >> zonas >> vias >> origen >> destino) || zonas <= 0 || vias < 0 ||
		origen < 0 || origen >= zonas || destino < 0 || destino >= zonas) {
		cerr << "Datos invalidos para Dijkstra.\n";
		return 1;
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
	vector<int> anterior(zonas, -1);
	vector<int> visitados;
	priority_queue<pair<long long, int>, vector<pair<long long, int>>, greater<pair<long long, int>>> pendientes;

	distancia[origen] = 0;
	pendientes.push({0, origen});

	while (!pendientes.empty()) {
		int actual = pendientes.top().second;
		long long tiempo = pendientes.top().first;
		pendientes.pop();

		if (tiempo != distancia[actual]) continue;
		visitados.push_back(actual);

		for (Via via : grafo[actual]) {
			long long nuevoTiempo = tiempo + via.minutos;
			if (nuevoTiempo < distancia[via.destino]) {
				distancia[via.destino] = nuevoTiempo;
				anterior[via.destino] = actual;
				pendientes.push({nuevoTiempo, via.destino});
			}
		}
	}

	if (distancia[destino] == infinito) {
		cout << "{\"reachable\":false,\"minutes\":null,\"path\":[],\"trace\":[";
	} else {
		vector<int> ruta;
		for (int nodo = destino; nodo != -1; nodo = anterior[nodo]) {
			ruta.push_back(nodo);
			if (nodo == origen) break;
		}
		if (ruta.back() != origen) {
			cerr << "No se pudo reconstruir la ruta.\n";
			return 1;
		}
		reverse(ruta.begin(), ruta.end());

		cout << "{\"reachable\":true,\"minutes\":" << distancia[destino] << ",\"path\":[";
		for (int i = 0; i < static_cast<int>(ruta.size()); i++) {
			if (i > 0) cout << ',';
			cout << ruta[i];
		}
		cout << "],\"trace\":[";
	}

	for (int i = 0; i < static_cast<int>(visitados.size()); i++) {
		if (i > 0) cout << ',';
		cout << visitados[i];
	}
	cout << "]}";
	return 0;
}
