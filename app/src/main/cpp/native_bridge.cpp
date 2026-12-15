#include <jni.h>
#include <string>
#include <vector>
#include <sstream>
#include <android/log.h>
#include "union_find.h"
#include "dijkstra.h"
#include "binary_search.h"

#define LOG_TAG "NativeAlgorithms"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_example_sistemadeambulancias_native_NativeAlgorithms_runUnionFindNative(
        JNIEnv *env,
        jobject /* this */,
        jint numNodes,
        jintArray edgesArray) {

    jint *edges = env->GetIntArrayElements(edgesArray, nullptr);
    jsize edgesLen = env->GetArrayLength(edgesArray);

    UnionFind uf(numNodes);
    std::vector<std::string> steps;

    for (int i = 0; i + 1 < edgesLen; i += 2) {
        uf.unite(edges[i], edges[i + 1], steps);
    }

    env->ReleaseIntArrayElements(edgesArray, edges, 0);

    // Build JSON output
    std::stringstream ss;
    ss << "{\"numComponents\":" << uf.get_num_components() << ",\"parents\":[";
    auto parents = uf.get_parents();
    for (size_t i = 0; i < parents.size(); ++i) {
        ss << parents[i] << (i + 1 < parents.size() ? "," : "");
    }
    ss << "],\"sizes\":[";
    auto sizes = uf.get_sizes();
    for (size_t i = 0; i < sizes.size(); ++i) {
        ss << sizes[i] << (i + 1 < sizes.size() ? "," : "");
    }
    ss << "],\"steps\":[";
    for (size_t i = 0; i < steps.size(); ++i) {
        ss << steps[i] << (i + 1 < steps.size() ? "," : "");
    }
    ss << "]}";

    return env->NewStringUTF(ss.str().c_str());
}

JNIEXPORT jstring JNICALL
Java_com_example_sistemadeambulancias_native_NativeAlgorithms_runDijkstraNative(
        JNIEnv *env,
        jobject /* this */,
        jint numNodes,
        jintArray edgesFlat, // triplet: u, v, weight
        jobjectArray roadNamesArray,
        jint source,
        jint target) {

    jint *edges = env->GetIntArrayElements(edgesFlat, nullptr);
    jsize edgesLen = env->GetArrayLength(edgesFlat);

    DijkstraGraph graph(numNodes);

    int numEdges = edgesLen / 3;
    for (int i = 0; i < numEdges; ++i) {
        int u = edges[i * 3];
        int v = edges[i * 3 + 1];
        int w = edges[i * 3 + 2];

        jstring jRoadName = (jstring) env->GetObjectArrayElement(roadNamesArray, i);
        const char *roadNameStr = env->GetStringUTFChars(jRoadName, nullptr);

        graph.add_edge(u, v, w, std::string(roadNameStr));

        env->ReleaseStringUTFChars(jRoadName, roadNameStr);
        env->DeleteLocalRef(jRoadName);
    }

    env->ReleaseIntArrayElements(edgesFlat, edges, 0);

    DijkstraResult result = graph.solve(source, target);

    // Build JSON string
    std::stringstream ss;
    ss << "{\"totalTime\":" << result.total_time << ",\"path\":[";
    for (size_t i = 0; i < result.path.size(); ++i) {
        ss << result.path[i] << (i + 1 < result.path.size() ? "," : "");
    }
    ss << "],\"distances\":[";
    for (size_t i = 0; i < result.distances.size(); ++i) {
        ss << result.distances[i] << (i + 1 < result.distances.size() ? "," : "");
    }
    ss << "],\"steps\":[";
    for (size_t i = 0; i < result.step_logs.size(); ++i) {
        ss << result.step_logs[i] << (i + 1 < result.step_logs.size() ? "," : "");
    }
    ss << "]}";

    return env->NewStringUTF(ss.str().c_str());
}

JNIEXPORT jstring JNICALL
Java_com_example_sistemadeambulancias_native_NativeAlgorithms_runBinarySearchNative(
        JNIEnv *env,
        jobject /* this */,
        jint minTime,
        jint maxTime,
        jintArray travelMatrixFlat,
        jint numAmbulances,
        jint numEmergencies,
        jint requiredEmergencies) {

    jint *matrix = env->GetIntArrayElements(travelMatrixFlat, nullptr);

    std::vector<std::vector<int>> travelMatrix(numAmbulances, std::vector<int>(numEmergencies, 0));
    for (int a = 0; a < numAmbulances; ++a) {
        for (int e = 0; e < numEmergencies; ++e) {
            travelMatrix[a][e] = matrix[a * numEmergencies + e];
        }
    }

    env->ReleaseIntArrayElements(travelMatrixFlat, matrix, 0);

    BinarySearchResult res = BinarySearchAnswer::solve(minTime, maxTime, travelMatrix, numAmbulances, requiredEmergencies);

    std::stringstream ss;
    ss << "{\"optimalTime\":" << res.min_max_response_time
       << ",\"iterations\":" << res.iterations
       << ",\"steps\":[";
    for (size_t i = 0; i < res.step_logs.size(); ++i) {
        ss << res.step_logs[i] << (i + 1 < res.step_logs.size() ? "," : "");
    }
    ss << "]}";

    return env->NewStringUTF(ss.str().c_str());
}

} // extern "C"
