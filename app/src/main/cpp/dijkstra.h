#ifndef DIJKSTRA_H
#define DIJKSTRA_H

#include <vector>
#include <string>
#include <queue>
#include <sstream>

struct Edge {
    int target;
    int weight;
    std::string road_name;
};

struct DijkstraResult {
    std::vector<int> distances;
    std::vector<int> path;
    int total_time;
    std::vector<std::string> step_logs;
};

class DijkstraGraph {
private:
    int num_nodes;
    std::vector<std::vector<Edge>> adj;

public:
    DijkstraGraph(int n);
    void add_edge(int u, int v, int weight, const std::string& name);
    DijkstraResult solve(int source, int target);
};

#endif // DIJKSTRA_H
