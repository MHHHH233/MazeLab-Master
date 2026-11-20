package com.mazelab.generator;

import com.mazelab.model.CellType;
import com.mazelab.model.Direction;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Random;

/**
 * Utility for braiding mazes by removing dead-ends to create loops.
 *
 * Braided mazes offer multiple alternative routes between cells,
 * making them perfect for testing shortest path optimality (BFS, A*)
 * vs non-optimal exploration (DFS).
 */
public final class BraidSupport {

    private BraidSupport() {}

    /**
     * Braids the given maze by removing dead-ends according to the braid factor.
     *
     * @param maze        the base maze to braid
     * @param braidFactor ratio of dead-ends to eliminate (0.0 = pure tree, 1.0 = no dead ends)
     * @param seed        PRNG seed for deterministic wall removal
     * @return a new braided Maze instance
     */
    public static Maze braid(Maze maze, double braidFactor, long seed) {
        Objects.requireNonNull(maze, "Maze cannot be null");
        if (braidFactor <= 0.0) {
            return maze;
        }

        double factor = Math.min(1.0, braidFactor);
        CellType[][] grid = maze.getGridCopy();
        int rows = maze.getRows();
        int cols = maze.getCols();

        Random rng = new Random(seed);

        // Find all dead-ends (logical open cells with only 1 open neighbor)
        List<Position> deadEnds = new ArrayList<>();
        for (int r = 1; r < rows - 1; r += 2) {
            for (int c = 1; c < cols - 1; c += 2) {
                if (grid[r][c] == CellType.OPEN) {
                    Position p = new Position(r, c);
                    int openNeighbors = 0;
                    for (Direction dir : Direction.values()) {
                        int nr = r + dir.getDeltaRow();
                        int nc = c + dir.getDeltaCol();
                        if (nr >= 0 && nr < rows && nc >= 0 && nc < cols && grid[nr][nc] == CellType.OPEN) {
                            openNeighbors++;
                        }
                    }
                    if (openNeighbors == 1) {
                        deadEnds.add(p);
                    }
                }
            }
        }

        // Shuffle dead-ends
        Collections.shuffle(deadEnds, rng);

        int targetsToRemove = (int) Math.round(deadEnds.size() * factor);
        int removed = 0;

        for (Position de : deadEnds) {
            if (removed >= targetsToRemove) break;

            List<Direction> candidateDirs = new ArrayList<>();
            for (Direction dir : Direction.values()) {
                int wallR = de.row() + dir.getDeltaRow();
                int wallC = de.col() + dir.getDeltaCol();
                int targetR = de.row() + dir.getDeltaRow() * 2;
                int targetC = de.col() + dir.getDeltaCol() * 2;

                // Ensure within perimeter
                if (targetR >= 1 && targetR < rows - 1 && targetC >= 1 && targetC < cols - 1) {
                    if (grid[wallR][wallC] == CellType.WALL && grid[targetR][targetC] == CellType.OPEN) {
                        candidateDirs.add(dir);
                    }
                }
            }

            if (!candidateDirs.isEmpty()) {
                Direction chosen = candidateDirs.get(rng.nextInt(candidateDirs.size()));
                int wallR = de.row() + chosen.getDeltaRow();
                int wallC = de.col() + chosen.getDeltaCol();
                grid[wallR][wallC] = CellType.OPEN;
                removed++;
            }
        }

        return new Maze(rows, cols, grid, maze.getStart(), maze.getGoal());
    }
}
