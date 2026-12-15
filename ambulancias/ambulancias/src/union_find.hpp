#pragma once
#include <numeric>
#include <utility>
#include <vector>

// Union Find (DSU) con compresión de caminos y unión por rango.
struct UnionFind {
    std::vector<int> padre, rango;

    UnionFind(int n) : padre(n), rango(n, 0) {
        std::iota(padre.begin(), padre.end(), 0);   // cada zona es su propio grupo
    }
    int find(int x) {
        if (padre[x] != x) padre[x] = find(padre[x]);   // compresión de caminos
        return padre[x];
    }
    bool unite(int a, int b) {
        a = find(a); b = find(b);
        if (a == b) return false;                   // ya estaban conectadas
        if (rango[a] < rango[b]) std::swap(a, b);
        padre[b] = a;                               // el árbol bajo cuelga del alto
        if (rango[a] == rango[b]) rango[a]++;
        return true;
    }
};
