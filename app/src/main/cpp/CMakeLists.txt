cmake_minimum_required(VERSION 3.22.1)

project("sistemadeambulancias")

add_library(
        sistemadeambulancias
        SHARED
        native_bridge.cpp
        union_find.cpp
        dijkstra.cpp
        binary_search.cpp
)

find_library(
        log-lib
        log
)

target_link_libraries(
        sistemadeambulancias
        ${log-lib}
)
