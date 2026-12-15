#include "binary_search.h"
#include <algorithm>

bool BinarySearchAnswer::check_feasibility(
    int max_time,
    const std::vector<std::vector<int>>& travel_matrix,
    int num_ambulances,
    int required_emergencies,
    std::vector<std::string>& detail_logs
) {
    int covered_emergencies = 0;
    int num_emergencies = travel_matrix.empty() ? 0 : travel_matrix[0].size();

    std::vector<bool> emergency_covered(num_emergencies, false);

    // Greedy coverage: for each emergency, check if at least one ambulance can reach it within max_time
    for (int e = 0; e < num_emergencies; ++e) {
        bool can_be_reached = false;
        int best_amb = -1;
        int best_time = 1e9;

        for (int a = 0; a < num_ambulances && a < (int)travel_matrix.size(); ++a) {
            int t = travel_matrix[a][e];
            if (t >= 0 && t <= max_time && t < best_time) {
                can_be_reached = true;
                best_amb = a;
                best_time = t;
            }
        }

        if (can_be_reached) {
            emergency_covered[e] = true;
            covered_emergencies++;
        }
    }

    std::stringstream ss;
    ss << "{\"test_time\":" << max_time
       << ",\"covered\":" << covered_emergencies
       << ",\"required\":" << required_emergencies
       << ",\"feasible\":" << (covered_emergencies >= required_emergencies ? "true" : "false") << "}";
    detail_logs.push_back(ss.str());

    return covered_emergencies >= required_emergencies;
}

BinarySearchResult BinarySearchAnswer::solve(
    int min_possible_time,
    int max_possible_time,
    const std::vector<std::vector<int>>& travel_matrix,
    int num_ambulances,
    int required_emergencies
) {
    BinarySearchResult result;
    result.min_max_response_time = -1;
    result.iterations = 0;

    int L = min_possible_time;
    int R = max_possible_time;

    std::stringstream ssInit;
    ssInit << "{\"action\":\"INIT\",\"low\":" << L << ",\"high\":" << R << ",\"required\":" << required_emergencies << "}";
    result.step_logs.push_back(ssInit.str());

    while (L <= R) {
        result.iterations++;
        int mid = L + (R - L) / 2;

        std::vector<std::string> details;
        bool feasible = check_feasibility(mid, travel_matrix, num_ambulances, required_emergencies, details);

        std::stringstream ssIter;
        ssIter << "{\"action\":\"EVALUATE_MID\",\"iteration\":" << result.iterations
               << ",\"low\":" << L << ",\"high\":" << R << ",\"mid\":" << mid
               << ",\"feasible\":" << (feasible ? "true" : "false") << "}";
        result.step_logs.push_back(ssIter.str());

        if (feasible) {
            result.min_max_response_time = mid;
            R = mid - 1; // Try to find a smaller maximum response time
            std::stringstream ssSucc;
            ssSucc << "{\"action\":\"NEW_BEST\",\"bestTime\":" << mid << ",\"newHigh\":" << R << "}";
            result.step_logs.push_back(ssSucc.str());
        } else {
            L = mid + 1; // Increase allowed time limit
            std::stringstream ssFail;
            ssFail << "{\"action\":\"INCREASE_TIME\",\"newLow\":" << L << "}";
            result.step_logs.push_back(ssFail.str());
        }
    }

    std::stringstream ssFin;
    ssFin << "{\"action\":\"FINISHED\",\"optimalTime\":" << result.min_max_response_time << ",\"iterations\":" << result.iterations << "}";
    result.step_logs.push_back(ssFin.str());

    return result;
}
