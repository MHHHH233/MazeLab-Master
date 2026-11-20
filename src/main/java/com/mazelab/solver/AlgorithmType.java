package com.mazelab.solver;

/**
 * Enumeration of supported pathfinding algorithms in MazeLab.
 */
public enum AlgorithmType {
    /**
     * Breadth-First Search: guarantees shortest path using FIFO queue traversal.
     */
    BFS("Breadth-First Search"),

    /**
     * Depth-First Search: deep iterative exploration using LIFO stack traversal.
     */
    DFS("Depth-First Search"),

    /**
     * A* Search: optimal directed search using priority queue and distance heuristics.
     */
    ASTAR("A* Search"),

    /**
     * Dijkstra's Algorithm: uniform cost search with zero heuristic bias (f(n) = g(n)).
     */
    DIJKSTRA("Dijkstra (Uniform Cost)"),

    /**
     * Greedy Best-First Search: directed search purely guided by heuristic distance (f(n) = h(n)).
     */
    GREEDY_BEST_FIRST("Greedy Best-First"),

    /**
     * Bidirectional BFS: expands simultaneous frontiers from Start and Goal until meeting in the middle.
     */
    BIDIRECTIONAL_BFS("Bidirectional BFS");

    private final String displayName;

    AlgorithmType(String displayName) {
        this.displayName = displayName;
    }

    /**
     * Returns the human-readable display name for UI rendering and reporting.
     *
     * @return algorithm display name
     */
    public String getDisplayName() {
        return displayName;
    }
}
