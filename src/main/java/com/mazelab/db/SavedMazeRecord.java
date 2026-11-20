package com.mazelab.db;

import com.mazelab.model.Position;

/**
 * Data Transfer Object representing a saved maze record in the JDBC database.
 */
public record SavedMazeRecord(
        long id,
        String name,
        int rows,
        int cols,
        long seed,
        String generator,
        Position start,
        Position goal,
        String asciiLayout,
        String createdAt
) {}
