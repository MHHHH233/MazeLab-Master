package com.mazelab.solver;

import com.mazelab.model.Maze;
import com.mazelab.model.Position;

/**
 * Unified solver contract for all pathfinding search algorithms in MazeLab.
 * Implementations must be pure and headless, operating on immutable maze snapshots
 * with 4-directional unit-cost orthogonal movement.
 */
public interface MazeSolver {

    /**
     * Returns the algorithm type identifier for this solver.
     *
     * @return the AlgorithmType
     */
    AlgorithmType getAlgorithmType();

    /**
     * Solves the given maze using its default start and goal positions.
     *
     * @param maze the maze to solve, non-null
     * @return the SearchResult containing path, metrics, and recorded event sequence
     * @throws IllegalArgumentException if maze is null
     */
    default SearchResult solve(Maze maze) {
        if (maze == null) {
            throw new IllegalArgumentException("Maze cannot be null");
        }
        return solve(maze, maze.getStart(), maze.getGoal());
    }

    /**
     * Solves the given maze using custom start and goal positions.
     *
     * @param maze        the maze to solve, non-null
     * @param customStart the starting position, non-null and within bounds
     * @param customGoal  the target position, non-null and within bounds
     * @return the SearchResult containing path, metrics, and recorded event sequence
     * @throws IllegalArgumentException if maze, customStart, or customGoal is null or out of bounds
     */
    SearchResult solve(Maze maze, Position customStart, Position customGoal);
}
