package com.mazelab.solver;

import com.mazelab.event.SearchEvent;
import com.mazelab.model.Position;

import java.util.List;
import java.util.Objects;

/**
 * Immutable outcome, metrics, and recorded event sequence of a pathfinding search run.
 *
 * @param algorithm     the algorithm that executed the search
 * @param pathFound     true if a traversable path from start to goal was discovered, false otherwise
 * @param path          ordered list of positions from start to goal (unmodifiable, empty or null if not found)
 * @param exploredCount total number of nodes popped from the frontier and evaluated
 * @param frontierCount total number of nodes added to the search frontier
 * @param durationNanos execution time of the pure search loop measured monotonically via System.nanoTime()
 * @param events        ordered sequence of discrete search events recorded during execution
 */
public record SearchResult(
    AlgorithmType algorithm,
    boolean pathFound,
    List<Position> path,
    int exploredCount,
    int frontierCount,
    long durationNanos,
    List<SearchEvent> events
) {

    /**
     * Canonical compact constructor enforcing invariants and defensive copying.
     */
    public SearchResult {
        Objects.requireNonNull(algorithm, "Algorithm cannot be null");
        path = (path != null) ? List.copyOf(path) : null;
        events = (events != null) ? List.copyOf(events) : List.of();
    }

    /**
     * Returns the execution duration in fractional milliseconds.
     *
     * @return duration in milliseconds
     */
    public double getDurationMillis() {
        return durationNanos / 1_000_000.0;
    }

    /**
     * Returns the total step count of the path (path.size() - 1), or 0 if no path exists.
     *
     * @return path length in unit steps
     */
    public int getPathLength() {
        return (path != null) ? Math.max(0, path.size() - 1) : 0;
    }
}
