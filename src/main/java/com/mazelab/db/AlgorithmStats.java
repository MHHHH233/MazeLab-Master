package com.mazelab.db;

/**
 * Aggregated telemetry statistics for a pathfinding algorithm calculated via SQL.
 */
public record AlgorithmStats(
        String algorithm,
        int totalRuns,
        int successfulRuns,
        double avgExplored,
        double avgDurationMs,
        int minPathLength
) {}
