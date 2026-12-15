#ifndef BINARY_SEARCH_H
#define BINARY_SEARCH_H

#include <vector>
#include <string>
#include <sstream>

struct BinarySearchResult {
    int min_max_response_time;
    int iterations;
    std::vector<std::string> step_logs;
};

class BinarySearchAnswer {
public:
    static bool check_feasibility(
        int max_time,
        const std::vector<std::vector<int>>& travel_matrix,
        int num_ambulances,
        int required_emergencies,
        std::vector<std::string>& detail_logs
    );

    static BinarySearchResult solve(
        int min_possible_time,
        int max_possible_time,
        const std::vector<std::vector<int>>& travel_matrix,
        int num_ambulances,
        int required_emergencies
    );
};

#endif // BINARY_SEARCH_H
