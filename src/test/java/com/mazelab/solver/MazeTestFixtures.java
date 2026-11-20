package com.mazelab.solver;

import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;

/**
 * Standard test fixtures producing valid Maze instances conforming to Maze invariants
 * (odd dimensions >= 3, perimeter walls intact, start and goal open and in-bounds).
 */
public final class MazeTestFixtures {

    private MazeTestFixtures() {
        // Utility class
    }

    /**
     * Creates a 3 x cols horizontal corridor maze with start at (1, 1) and goal at (1, cols - 2).
     * Only row 1 from col 1 to cols - 2 is OPEN. All other cells are WALL.
     *
     * @param length if length >= 5 and odd, treated as physical cols; otherwise cols = 2 * length + 1.
     * @return valid corridor Maze instance
     */
    public static Maze createCorridorMaze(int length) {
        int cols;
        if (length >= 5 && length % 2 != 0) {
            cols = length;
        } else {
            cols = 2 * length + 1;
        }
        if (cols < 3) {
            cols = 3;
        }
        if (cols % 2 == 0) {
            cols += 1;
        }
        int rows = 3;

        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                grid[r][c] = CellType.WALL;
            }
        }
        for (int c = 1; c < cols - 1; c++) {
            grid[1][c] = CellType.OPEN;
        }

        return new Maze(rows, cols, grid, new Position(1, 1), new Position(1, cols - 2));
    }

    /**
     * Creates a 7x7 branching maze with an 8-step optimal direct route along column 1 and row 5,
     * versus a 14-step detour route weaving through rows 1..4.
     * Start is (1, 1) and Goal is (5, 5).
     *
     * @return valid branching Maze instance
     */
    public static Maze createBranchingMaze() {
        int rows = 7;
        int cols = 7;
        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                grid[r][c] = CellType.WALL;
            }
        }

        // Direct optimal route (8 steps):
        // (1,1) -> (2,1) -> (3,1) -> (4,1) -> (5,1) -> (5,2) -> (5,3) -> (5,4) -> (5,5)
        grid[1][1] = CellType.OPEN;
        grid[2][1] = CellType.OPEN;
        grid[3][1] = CellType.OPEN;
        grid[4][1] = CellType.OPEN;
        grid[5][1] = CellType.OPEN;
        grid[5][2] = CellType.OPEN;
        grid[5][3] = CellType.OPEN;
        grid[5][4] = CellType.OPEN;
        grid[5][5] = CellType.OPEN;

        // Long detour route (14 steps):
        // (1,1) -> (1,2) -> (1,3) -> (1,4) -> (1,5) [4 steps]
        // -> (2,5) [1 step]
        // -> (3,5) -> (3,4) [2 steps]
        // -> (2,4) -> (2,3) [2 steps]
        // -> (3,3) -> (4,3) [2 steps]
        // -> (4,4) -> (4,5) [2 steps]
        // -> (5,5) [1 step]
        // Total detour steps = 14
        grid[1][2] = CellType.OPEN;
        grid[1][3] = CellType.OPEN;
        grid[1][4] = CellType.OPEN;
        grid[1][5] = CellType.OPEN;

        grid[2][5] = CellType.OPEN;

        grid[3][5] = CellType.OPEN;
        grid[3][4] = CellType.OPEN;

        grid[2][4] = CellType.OPEN;
        grid[2][3] = CellType.OPEN;

        grid[3][3] = CellType.OPEN;
        grid[4][3] = CellType.OPEN;

        grid[4][4] = CellType.OPEN;
        grid[4][5] = CellType.OPEN;

        return new Maze(rows, cols, grid, new Position(1, 1), new Position(5, 5));
    }

    /**
     * Creates an N x N open room maze where all interior cells are OPEN and outer perimeter is WALL.
     * Start is (1, 1) and Goal is (size - 2, size - 2).
     *
     * @param size physical grid size (must be odd and >= 3)
     * @return valid open room Maze instance
     */
    public static Maze createOpenRoomMaze(int size) {
        if (size < 3) {
            size = 3;
        }
        if (size % 2 == 0) {
            size += 1;
        }

        CellType[][] grid = new CellType[size][size];
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (r == 0 || r == size - 1 || c == 0 || c == size - 1) {
                    grid[r][c] = CellType.WALL;
                } else {
                    grid[r][c] = CellType.OPEN;
                }
            }
        }

        return new Maze(size, size, grid, new Position(1, 1), new Position(size - 2, size - 2));
    }

    /**
     * Creates a maze where a solid vertical wall divides the grid, making the goal unreachable.
     * Start is (1, 1) and Goal is (rows - 2, cols - 2).
     *
     * @param rows physical rows (odd >= 3)
     * @param cols physical cols (odd >= 3)
     * @return valid Maze instance with unreachable goal
     */
    public static Maze createWalledOffGoalMaze(int rows, int cols) {
        if (rows < 3) rows = 3;
        if (rows % 2 == 0) rows += 1;
        if (cols < 5) cols = 5;
        if (cols % 2 == 0) cols += 1;

        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                grid[r][c] = CellType.WALL;
            }
        }

        int wallCol = cols / 2; // e.g., col 3 in 7x7

        // Open reachable left partition
        for (int r = 1; r < rows - 1; r++) {
            for (int c = 1; c < wallCol; c++) {
                grid[r][c] = CellType.OPEN;
            }
        }

        // Open goal cell on the right partition (and surrounding cells)
        for (int r = 1; r < rows - 1; r++) {
            for (int c = wallCol + 1; c < cols - 1; c++) {
                grid[r][c] = CellType.OPEN;
            }
        }

        // wallCol remains entirely WALL from row 0 to row rows - 1
        return new Maze(rows, cols, grid, new Position(1, 1), new Position(rows - 2, cols - 2));
    }

    /**
     * Creates a 7x7 cul-de-sac maze where start is inside a deep dead-end facing away from the goal.
     * Start is (5, 1) and Goal is (1, 5).
     *
     * @return valid cul-de-sac Maze instance
     */
    public static Maze createCulDeSacMaze() {
        int rows = 7;
        int cols = 7;
        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                grid[r][c] = CellType.WALL;
            }
        }

        // Cul-de-sac from (5,1) up through (4,1), (3,1), then branching through (3,3) to goal (1,5)
        grid[5][1] = CellType.OPEN; // Start
        grid[4][1] = CellType.OPEN;
        grid[3][1] = CellType.OPEN;
        grid[2][1] = CellType.OPEN;
        grid[1][1] = CellType.OPEN;
        grid[1][2] = CellType.OPEN;
        grid[1][3] = CellType.OPEN;
        grid[2][3] = CellType.OPEN;
        grid[3][3] = CellType.OPEN;
        grid[3][4] = CellType.OPEN;
        grid[3][5] = CellType.OPEN;
        grid[2][5] = CellType.OPEN;
        grid[1][5] = CellType.OPEN; // Goal

        return new Maze(rows, cols, grid, new Position(5, 1), new Position(1, 5));
    }

    /**
     * Creates a 5x5 cyclic maze with a central wall pillar at (2, 2) and a loop around it.
     * Start is (1, 1) and Goal is (3, 3).
     *
     * @return valid cyclic Maze instance
     */
    public static Maze createCyclicMaze() {
        int rows = 5;
        int cols = 5;
        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                grid[r][c] = CellType.WALL;
            }
        }

        // Open 3x3 ring around center pillar (2, 2)
        grid[1][1] = CellType.OPEN; // Start
        grid[1][2] = CellType.OPEN;
        grid[1][3] = CellType.OPEN;
        grid[2][1] = CellType.OPEN;
        grid[2][2] = CellType.WALL; // Center pillar
        grid[2][3] = CellType.OPEN;
        grid[3][1] = CellType.OPEN;
        grid[3][2] = CellType.OPEN;
        grid[3][3] = CellType.OPEN; // Goal

        return new Maze(rows, cols, grid, new Position(1, 1), new Position(3, 3));
    }

    /**
     * Generates a deterministic perfect maze using RandomizedDfsGenerator.
     *
     * @param rows physical rows
     * @param cols physical cols
     * @param seed PRNG seed
     * @return valid generated Maze instance
     */
    public static Maze createGeneratedMaze(int rows, int cols, long seed) {
        RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
        return generator.generate(rows, cols, seed);
    }
}
