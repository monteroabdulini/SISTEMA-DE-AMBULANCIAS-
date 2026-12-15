#ifndef UNION_FIND_H
#define UNION_FIND_H

#include <vector>
#include <string>
#include <sstream>

class UnionFind {
private:
    std::vector<int> parent;
    std::vector<int> rank;
    std::vector<int> size;
    int num_components;

public:
    UnionFind(int n);
    int find(int i, std::vector<std::string>& steps);
    bool unite(int i, int j, std::vector<std::string>& steps);
    bool connected(int i, int j);
    int get_num_components() const;
    std::vector<int> get_parents() const;
    std::vector<int> get_sizes() const;
};

#endif // UNION_FIND_H
