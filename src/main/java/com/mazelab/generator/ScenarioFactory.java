package com.mazelab.generator;

import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.MazeDimensions;
import com.mazelab.model.Position;

import java.util.Arrays;

/**
 * Factory for creating predefined benchmark and pedagogical obstacle scenarios.
 */
public final class ScenarioFactory {

    private ScenarioFactory() {}

    /**
     * Creates an Open Arena with no internal walls except the perimeter.
     * Demonstrates BFS exponential wave propagation vs A* straight-line heuristic convergence.
     */
    public static Maze createOpenArena(int rows, int cols) {
        MazeDimensions.validateDimensions(rows, cols);

        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            Arrays.fill(grid[r], CellType.OPEN);
        }

        // Perimeter
        for (int c = 0; c < cols; c++) {
            grid[0][c] = CellType.WALL;
            grid[rows - 1][c] = CellType.WALL;
        }
        for (int r = 0; r < rows; r++) {
            grid[r][0] = CellType.WALL;
            grid[r][cols - 1] = CellType.WALL;
        }

        return new Maze(rows, cols, grid, new Position(1, 1), new Position(rows - 2, cols - 2));
    }

    /**
     * Creates a classic "Horseshoe Trap" (U-shaped obstacle facing the goal).
     * The goal is directly ahead, but blocked by a deep concave wall cup.
     * Greedy Best-First search gets lured into the trap; A* and BFS explore around it.
     */
    public static Maze createHorseshoeTrap(int rows, int cols) {
        MazeDimensions.validateDimensions(rows, cols);

        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            Arrays.fill(grid[r], CellType.OPEN);
        }

        // Perimeter
        for (int c = 0; c < cols; c++) {
            grid[0][c] = CellType.WALL;
            grid[rows - 1][c] = CellType.WALL;
        }
        for (int r = 0; r < rows; r++) {
            grid[r][0] = CellType.WALL;
            grid[r][cols - 1] = CellType.WALL;
        }

        int midR = rows / 2;
        int midC = cols / 2;
        int halfSize = Math.max(2, Math.min(rows, cols) / 4);

        int top = Math.max(1, midR - halfSize);
        int bottom = Math.min(rows - 2, midR + halfSize);
        int left = Math.max(1, midC - halfSize);
        int right = Math.min(cols - 2, midC + halfSize);

        // Build U-cup: top wall, bottom wall, right wall (facing goal at bottom-right)
        for (int c = left; c <= right; c++) {
            grid[top][c] = CellType.WALL;
            grid[bottom][c] = CellType.WALL;
        }
        for (int r = top; r <= bottom; r++) {
            grid[r][right] = CellType.WALL;
        }

        Position start = new Position(midR, midC);
        Position goal = new Position(rows - 2, cols - 2);

        // Ensure start and goal are open
        grid[start.row()][start.col()] = CellType.OPEN;
        grid[goal.row()][goal.col()] = CellType.OPEN;

        return new Maze(rows, cols, grid, start, goal);
    }

    /**
     * Creates a Bottleneck scenario: two large open chambers connected by a single 1-cell doorway.
     */
    public static Maze createBottleneck(int rows, int cols) {
        MazeDimensions.validateDimensions(rows, cols);

        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            Arrays.fill(grid[r], CellType.OPEN);
        }

        // Perimeter
        for (int c = 0; c < cols; c++) {
            grid[0][c] = CellType.WALL;
            grid[rows - 1][c] = CellType.WALL;
        }
        for (int r = 0; r < rows; r++) {
            grid[r][0] = CellType.WALL;
            grid[r][cols - 1] = CellType.WALL;
        }

        int midC = cols / 2;
        int doorR = rows / 2;

        // Vertical dividing wall
        for (int r = 1; r < rows - 1; r++) {
            if (r != doorR) {
                grid[r][midC] = CellType.WALL;
            }
        }

        return new Maze(rows, cols, grid, new Position(1, 1), new Position(rows - 2, cols - 2));
    }
}
