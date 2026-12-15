#pragma once
#include <functional>
#include <queue>
#include <utility>
#include <vector>

const int INF = 1000000000;
struct Arista { int v, t; };
using Grafo = std::vector<std::vector<Arista>>;
// tipo 'V' = se visita el nodo u; 'M' = se mejora el tiempo de v pasando por u
struct Paso { char tipo; int u, v, d; };

// Tiempos mínimos desde origen. O((V + E) log V)
inline std::vector<int> dijkstra(const Grafo& g, int origen, std::vector<int>& padre,
                                 std::vector<Paso>* pasos = nullptr) {
    std::vector<int> dist(g.size(), INF);
    padre.assign(g.size(), -1);
    using P = std::pair<int, int>;                  // (tiempo, nodo)
    std::priority_queue<P, std::vector<P>, std::greater<P>> cola;
    dist[origen] = 0;
    cola.push({0, origen});
    while (!cola.empty()) {
        auto [d, u] = cola.top();
        cola.pop();
        if (d > dist[u]) continue;                  // entrada antigua de la cola
        if (pasos) pasos->push_back({'V', u, u, d});
        for (const Arista& a : g[u]) {
            if (d + a.t < dist[a.v]) {              // relajación
                dist[a.v] = d + a.t;
                padre[a.v] = u;
                cola.push({dist[a.v], a.v});
                if (pasos) pasos->push_back({'M', u, a.v, dist[a.v]});
            }
        }
    }
    return dist;
}
