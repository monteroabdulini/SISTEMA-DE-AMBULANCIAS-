#pragma once
#include <algorithm>
#include <utility>
#include <vector>
#include "dijkstra.hpp"

// tiempo[a][e] = minutos que tarda la ambulancia a en llegar a la emergencia e
using Matriz = std::vector<std::vector<int>>;

// Emparejamiento bipartito (Kuhn): intenta dar una emergencia a la ambulancia a.
inline bool asignar(int a, int limite, const Matriz& tiempo,
                    std::vector<int>& duenio, std::vector<bool>& visto) {
    for (int e = 0; e < (int)duenio.size(); e++) {
        if (tiempo[a][e] > limite || visto[e]) continue;
        visto[e] = true;
        // libre, o su ambulancia actual puede irse a otra
        if (duenio[e] == -1 || asignar(duenio[e], limite, tiempo, duenio, visto)) {
            duenio[e] = a;
            return true;
        }
    }
    return false;
}

// Factibilidad: cuántas emergencias se atienden en "limite" minutos
// (cada ambulancia atiende como máximo una).
inline int atendidas(int limite, const Matriz& tiempo, std::vector<int>& duenio) {
    std::fill(duenio.begin(), duenio.end(), -1);
    int total = 0;
    for (int a = 0; a < (int)tiempo.size(); a++) {
        std::vector<bool> visto(duenio.size(), false);
        if (asignar(a, limite, tiempo, duenio, visto)) total++;
    }
    return total;
}

struct Iteracion { int lo, hi, mid, cubiertas; std::vector<int> duenio; };

// Menor límite con el que se atienden al menos k emergencias; -1 si es imposible.
inline int minimoTiempo(const Matriz& tiempo, int emergencias, int k,
                        std::vector<Iteracion>& historial) {
    int lo = 0, hi = 0;
    for (const auto& fila : tiempo)
        for (int t : fila)
            if (t < INF) hi = std::max(hi, t);
    std::vector<int> duenio(emergencias);
    if (atendidas(hi, tiempo, duenio) < k) return -1;
    while (lo < hi) {
        int mid = lo + (hi - lo) / 2;
        int c = atendidas(mid, tiempo, duenio);
        historial.push_back({lo, hi, mid, c, duenio});
        if (c >= k) hi = mid;       // alcanza: probamos un límite menor
        else lo = mid + 1;          // no alcanza: hace falta más tiempo
    }
    return lo;
}
