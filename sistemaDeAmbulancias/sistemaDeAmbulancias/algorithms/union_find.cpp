#include <iostream>
#include <vector>

using namespace std;

vector<int> representante;
vector<int> rango;

void inicializar(int cantidad) {
	representante.resize(cantidad);
	rango.assign(cantidad, 0);

	for (int i = 0; i < cantidad; i++) {
		representante[i] = i;
	}
}

int buscar(int nodo) {
	if (representante[nodo] != nodo) {
		representante[nodo] = buscar(representante[nodo]);
	}
	return representante[nodo];
}

bool unir(int primero, int segundo) {
	primero = buscar(primero);
	segundo = buscar(segundo);

	if (primero == segundo) {
		return false;
	}

	if (rango[primero] < rango[segundo]) {
		representante[primero] = segundo;
	} else if (rango[primero] > rango[segundo]) {
		representante[segundo] = primero;
	} else {
		representante[segundo] = primero;
		rango[primero]++;
	}

	return true;
}

struct PasoUnion {
	int desde;
	int hasta;
	int raizDesde;
	int raizHasta;
	bool unido;
};

int main() {
	int zonas, vias;
	if (!(cin >> zonas >> vias) || zonas <= 0 || vias < 0) {
		cerr << "Datos invalidos para Union Find.\n";
		return 1;
	}

	vector<int> desde(vias);
	vector<int> hasta(vias);
	vector<int> minutos(vias);

	for (int i = 0; i < vias; i++) {
		cin >> desde[i] >> hasta[i] >> minutos[i];
		if (!cin || desde[i] < 0 || desde[i] >= zonas || hasta[i] < 0 || hasta[i] >= zonas || minutos[i] <= 0) {
			cerr << "Via invalida.\n";
			return 1;
		}
	}

	inicializar(zonas);
	vector<PasoUnion> pasos;

	for (int i = 0; i < vias; i++) {
		int raizDesde = buscar(desde[i]);
		int raizHasta = buscar(hasta[i]);
		bool unido = unir(desde[i], hasta[i]);
		pasos.push_back({desde[i], hasta[i], raizDesde, raizHasta, unido});
	}

	vector<int> idComponente(zonas, -1);
	int cantidadComponentes = 0;
	vector<int> componentes(zonas);

	for (int i = 0; i < zonas; i++) {
		int raiz = buscar(i);
		if (idComponente[raiz] == -1) {
			idComponente[raiz] = cantidadComponentes++;
		}
		componentes[i] = idComponente[raiz];
	}

	cout << "{\"count\":" << cantidadComponentes << ",\"components\":[";
	for (int i = 0; i < zonas; i++) {
		if (i > 0) cout << ',';
		cout << componentes[i];
	}

	cout << "],\"unions\":[";
	for (int i = 0; i < static_cast<int>(pasos.size()); i++) {
		if (i > 0) cout << ',';
		const PasoUnion& paso = pasos[i];
		cout << "{\"from\":" << paso.desde
			<< ",\"to\":" << paso.hasta
			<< ",\"rootFrom\":" << paso.raizDesde
			<< ",\"rootTo\":" << paso.raizHasta
			<< ",\"merged\":" << (paso.unido ? "true" : "false")
			<< ",\"component\":" << componentes[paso.desde] << '}';
	}
	cout << "]}";
	return 0;
}
