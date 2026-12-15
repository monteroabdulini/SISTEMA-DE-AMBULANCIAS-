// Servidor local: sirve la web y ejecuta los algoritmos.
#include <iostream>
#include <sstream>
#include <string>
#include "httplib.h"
#include "union_find.hpp"
#include "dijkstra.hpp"
#include "busqueda_binaria.hpp"
using namespace std;

struct Via { int a, b, t, cerrada; };
struct Caso {
    int n = 0, k = 1, origen = -1, destino = -1;
    vector<Via> vias;
    vector<int> amb, hosp, emer;
    bool valido(int x) const { return x >= 0 && x < n; }
};

// Formato: una letra y sus números. N n | R a b t cerrada | A x | H x | E x | K k | S x | D x
Caso leer(const string& cuerpo) {
    Caso c;
    istringstream in(cuerpo);
    char tipo; int x;
    while (in >> tipo) {
        if (tipo == 'R') {
            Via v;
            in >> v.a >> v.b >> v.t >> v.cerrada;
            if (c.valido(v.a) && c.valido(v.b) && v.t > 0 && v.t <= 1000) c.vias.push_back(v);
            continue;
        }
        if (!(in >> x)) break;
        if (tipo == 'N' && x > 0 && x <= 100) c.n = x;
        else if (tipo == 'K') c.k = x;
        else if (!c.valido(x)) continue;
        else if (tipo == 'A') c.amb.push_back(x);
        else if (tipo == 'H') c.hosp.push_back(x);
        else if (tipo == 'E') c.emer.push_back(x);
        else if (tipo == 'S') c.origen = x;
        else if (tipo == 'D') c.destino = x;
    }
    return c;
}

Grafo construir(const Caso& c) {
    Grafo g(c.n);
    for (const Via& v : c.vias)
        if (!v.cerrada) {
            g[v.a].push_back({v.b, v.t});
            g[v.b].push_back({v.a, v.t});
        }
    return g;
}

// Convierte una lista a JSON usando f para cada elemento
template <class T, class F>
string lista(const vector<T>& v, F f) {
    string s = "[";
    for (size_t i = 0; i < v.size(); i++) s += (i ? "," : "") + f(v[i]);
    return s + "]";
}
string numeros(const vector<int>& v) { return lista(v, [](int x) { return to_string(x); }); }

vector<int> camino(const vector<int>& padre, int fin) {
    vector<int> r;
    for (int x = fin; x != -1; x = padre[x]) r.insert(r.begin(), x);
    return r;
}

string resolverUnionFind(const Caso& c) {
    UnionFind uf(c.n);
    auto grupos = [&] {
        vector<int> g;
        for (int i = 0; i < c.n; i++) g.push_back(uf.find(i));
        return g;
    };
    string pasos;
    for (const Via& v : c.vias) {
        if (v.cerrada) continue;
        bool unio = uf.unite(v.a, v.b);
        pasos += string(pasos.empty() ? "" : ",") + "{\"a\":" + to_string(v.a) +
                 ",\"b\":" + to_string(v.b) + ",\"unio\":" + (unio ? "true" : "false") +
                 ",\"grupo\":" + numeros(grupos()) + "}";
    }
    return "{\"pasos\":[" + pasos + "],\"grupo\":" + numeros(grupos()) + "}";
}

string resolverDijkstra(const Caso& c) {
    if (c.origen < 0) return "{\"error\":\"Elige el origen de la ruta.\"}";
    vector<int> padre;
    vector<Paso> pasos;
    vector<int> dist = dijkstra(construir(c), c.origen, padre, &pasos);
    int fin = c.destino;
    if (fin < 0)                                    // sin destino: hospital más cercano
        for (int h : c.hosp)
            if (dist[h] < INF && (fin < 0 || dist[h] < dist[fin])) fin = h;
    bool llega = fin >= 0 && dist[fin] < INF;
    string p = lista(pasos, [](const Paso& s) {
        return string("{\"tipo\":\"") + s.tipo + "\",\"u\":" + to_string(s.u) +
               ",\"v\":" + to_string(s.v) + ",\"d\":" + to_string(s.d) + "}";
    });
    return "{\"pasos\":" + p + ",\"ruta\":" + (llega ? numeros(camino(padre, fin)) : "[]") +
           ",\"tiempo\":" + to_string(llega ? dist[fin] : -1) + "}";
}

string resolverBusqueda(const Caso& c) {
    if (c.amb.empty() || c.emer.empty())
        return "{\"error\":\"Coloca al menos una ambulancia y una emergencia.\"}";
    if (c.k < 1 || c.k > (int)c.emer.size() || c.k > (int)c.amb.size())
        return "{\"error\":\"K debe estar entre 1 y el menor entre ambulancias y emergencias.\"}";
    Grafo g = construir(c);
    Matriz tiempo;
    vector<vector<int>> padres;
    for (int a : c.amb) {                           // Dijkstra desde cada ambulancia
        vector<int> padre;
        vector<int> dist = dijkstra(g, a, padre);
        vector<int> fila;
        for (int e : c.emer) fila.push_back(dist[e]);
        tiempo.push_back(fila);
        padres.push_back(padre);
    }
    vector<Iteracion> hist;
    int T = minimoTiempo(tiempo, c.emer.size(), c.k, hist);
    auto rutas = [&](const vector<int>& duenio) {
        vector<string> r;
        for (size_t e = 0; e < duenio.size(); e++)
            if (duenio[e] >= 0) r.push_back(numeros(camino(padres[duenio[e]], c.emer[e])));
        return lista(r, [](const string& s) { return s; });
    };
    string it = lista(hist, [&](const Iteracion& i) {
        return "{\"lo\":" + to_string(i.lo) + ",\"hi\":" + to_string(i.hi) +
               ",\"mid\":" + to_string(i.mid) + ",\"n\":" + to_string(i.cubiertas) +
               ",\"rutas\":" + rutas(i.duenio) + "}";
    });
    vector<int> duenio(c.emer.size(), -1);
    if (T >= 0) atendidas(T, tiempo, duenio);
    return "{\"iter\":" + it + ",\"T\":" + to_string(T) + ",\"rutas\":" + rutas(duenio) + "}";
}

int main() {
    httplib::Server s;
    if (!s.set_mount_point("/", "./web")) {
        cerr << "No se encontro ./web. Ejecuta desde la carpeta del proyecto.\n";
        return 1;
    }
    auto ruta = [&](const char* url, string (*f)(const Caso&)) {
        s.Post(url, [f](const httplib::Request& req, httplib::Response& res) {
            res.set_content(f(leer(req.body)), "application/json");
        });
    };
    ruta("/api/unionfind", resolverUnionFind);
    ruta("/api/dijkstra", resolverDijkstra);
    ruta("/api/busqueda", resolverBusqueda);
    cout << "Abre http://localhost:8080" << endl;
    if (!s.listen("127.0.0.1", 8080)) cerr << "El puerto 8080 esta ocupado.\n";
}
