package com.mazelab.generator;

import com.mazelab.model.Maze;

/**
 * Interface for deterministic maze generators.
 * Implementations must be pure Java and free of JavaFX imports.
 */
public interface MazeGenerator {

    /**
     * Generates an immutable Maze of the specified physical dimensions using the given PRNG seed.
     *
     * @param rows physical row count (must be odd and >= 3)
     * @param cols physical column count (must be odd and >= 3)
     * @param seed PRNG seed for deterministic generation
     * @return an immutable, fully-connected Maze instance
     * @throws IllegalArgumentException if rows or cols violate dimension constraints
     */
    Maze generate(int rows, int cols, long seed);
}
