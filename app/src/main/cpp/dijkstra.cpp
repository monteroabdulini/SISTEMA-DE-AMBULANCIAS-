#include "dijkstra.h"
#include <limits>
#include <algorithm>

const int INF = 1e9;

DijkstraGraph::DijkstraGraph(int n) : num_nodes(n) {
    adj.resize(n);
}

void DijkstraGraph::add_edge(int u, int v, int weight, const std::string& name) {
    if (u >= 0 && u < num_nodes && v >= 0 && v < num_nodes) {
        adj[u].push_back({v, weight, name});
        adj[v].push_back({u, weight, name}); // Undirected roads in La Paz
    }
}

DijkstraResult DijkstraGraph::solve(int source, int target) {
    DijkstraResult result;
    result.distances.assign(num_nodes, INF);
    std::vector<int> parent(num_nodes, -1);
    std::vector<bool> visited(num_nodes, false);

    result.distances[source] = 0;

    // Priority Queue: pair<distance, node>
    std::priority_queue<std::pair<int, int>, std::vector<std::pair<int, int>>, std::greater<std::pair<int, int>>> pq;
    pq.push({0, source});

    std::stringstream ssInit;
    ssInit << "{\"action\":\"INIT\",\"source\":" << source << ",\"target\":" << target << "}";
    result.step_logs.push_back(ssInit.str());

    while (!pq.empty()) {
        auto [d, u] = pq.top();
        pq.pop();

        if (visited[u]) continue;
        visited[u] = true;

        std::stringstream ssPop;
        ssPop << "{\"action\":\"VISIT_NODE\",\"node\":" << u << ",\"dist\":" << d << "}";
        result.step_logs.push_back(ssPop.str());

        if (u == target) {
            std::stringstream ssTarget;
            ssTarget << "{\"action\":\"REACH_TARGET\",\"target\":" << target << ",\"totalDist\":" << d << "}";
            result.step_logs.push_back(ssTarget.str());
            break;
        }

        for (const auto& edge : adj[u]) {
            int v = edge.target;
            int weight = edge.weight;

            std::stringstream ssExamine;
            ssExamine << "{\"action\":\"EXAMINE_EDGE\",\"from\":" << u << ",\"to\":" << v << ",\"weight\":" << weight << ",\"road\":\"" << edge.road_name << "\"}";
            result.step_logs.push_back(ssExamine.str());

            if (result.distances[u] + weight < result.distances[v]) {
                int oldDist = result.distances[v];
                result.distances[v] = result.distances[u] + weight;
                parent[v] = u;
                pq.push({result.distances[v], v});

                std::stringstream ssRelax;
                ssRelax << "{\"action\":\"RELAX_EDGE\",\"from\":" << u << ",\"to\":" << v << ",\"oldDist\":" << oldDist << ",\"newDist\":" << result.distances[v] << "}";
                result.step_logs.push_back(ssRelax.str());
            }
        }
    }

    // Path Reconstruction
    if (result.distances[target] != INF) {
        result.total_time = result.distances[target];
        for (int curr = target; curr != -1; curr = parent[curr]) {
            result.path.push_back(curr);
        }
        std::reverse(result.path.begin(), result.path.end());
    } else {
        result.total_time = -1; // Unreachable
    }

    return result;
}
