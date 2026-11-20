package com.mazelab.db;

/**
 * Data Transfer Object representing an algorithm search execution log entry in SQLite.
 */
public record ExecutionLogRecord(
        long id,
        String algorithm,
        int rows,
        int cols,
        long seed,
        boolean pathFound,
        int exploredCount,
        int frontierCount,
        int pathLength,
        long durationNanos,
        double durationMs,
        String executedAt
) {}
