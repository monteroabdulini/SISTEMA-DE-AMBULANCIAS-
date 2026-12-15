#include "union_find.h"

UnionFind::UnionFind(int n) {
    parent.resize(n);
    rank.resize(n, 0);
    size.resize(n, 1);
    num_components = n;
    for (int i = 0; i < n; ++i) {
        parent[i] = i;
    }
}

int UnionFind::find(int i, std::vector<std::string>& steps) {
    int root = i;
    while (root != parent[root]) {
        std::stringstream ss;
        ss << "{\"action\":\"FIND_STEP\",\"node\":" << root << ",\"parent\":" << parent[root] << "}";
        steps.push_back(ss.str());
        root = parent[root];
    }

    // Path compression
    int curr = i;
    while (curr != root) {
        int next = parent[curr];
        parent[curr] = root;
        std::stringstream ss;
        ss << "{\"action\":\"PATH_COMPRESSION\",\"node\":" << curr << ",\"newParent\":" << root << "}";
        steps.push_back(ss.str());
        curr = next;
    }

    return root;
}

bool UnionFind::unite(int i, int j, std::vector<std::string>& steps) {
    std::stringstream ssStart;
    ssStart << "{\"action\":\"UNITE_START\",\"u\":" << i << ",\"v\":" << j << "}";
    steps.push_back(ssStart.str());

    int rootI = find(i, steps);
    int rootJ = find(j, steps);

    if (rootI != rootJ) {
        if (rank[rootI] < rank[rootJ]) {
            parent[rootI] = rootJ;
            size[rootJ] += size[rootI];
            std::stringstream ss;
            ss << "{\"action\":\"LINK\",\"child\":" << rootI << ",\"parent\":" << rootJ << ",\"newSize\":" << size[rootJ] << "}";
            steps.push_back(ss.str());
        } else if (rank[rootI] > rank[rootJ]) {
            parent[rootJ] = rootI;
            size[rootI] += size[rootJ];
            std::stringstream ss;
            ss << "{\"action\":\"LINK\",\"child\":" << rootJ << ",\"parent\":" << rootI << ",\"newSize\":" << size[rootI] << "}";
            steps.push_back(ss.str());
        } else {
            parent[rootJ] = rootI;
            rank[rootI]++;
            size[rootI] += size[rootJ];
            std::stringstream ss;
            ss << "{\"action\":\"LINK_SAME_RANK\",\"child\":" << rootJ << ",\"parent\":" << rootI << ",\"newRank\":" << rank[rootI] << ",\"newSize\":" << size[rootI] << "}";
            steps.push_back(ss.str());
        }
        num_components--;
        return true;
    }

    std::stringstream ssSame;
    ssSame << "{\"action\":\"ALREADY_CONNECTED\",\"root\":" << rootI << "}";
    steps.push_back(ssSame.str());
    return false;
}

bool UnionFind::connected(int i, int j) {
    std::vector<std::string> dummy;
    return find(i, dummy) == find(j, dummy);
}

int UnionFind::get_num_components() const {
    return num_components;
}

std::vector<int> UnionFind::get_parents() const {
    return parent;
}

std::vector<int> UnionFind::get_sizes() const {
    return size;
}
