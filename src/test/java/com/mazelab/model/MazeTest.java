package com.mazelab.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Feature F1: Maze Grid Model & Invariant Validation Tests")
class MazeTest {

    private CellType[][] createValidGrid(int rows, int cols) {
        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                if (r == 0 || r == rows - 1 || c == 0 || c == cols - 1) {
                    grid[r][c] = CellType.WALL;
                } else {
                    grid[r][c] = CellType.OPEN;
                }
            }
        }
        return grid;
    }

    @Test
    @Tag("tier1")
    @DisplayName("F1-T1-05: Maze constructor stores dimensions, start, goal, and initializes correctly")
    void testValidMazeConstructionAndAccessors() {
        CellType[][] grid = createValidGrid(5, 5);
        Position start = new Position(1, 1);
        Position goal = new Position(3, 3);

        Maze maze = new Maze(5, 5, grid, start, goal);

        assertEquals(5, maze.getRows());
        assertEquals(5, maze.getCols());
        assertEquals(start, maze.getStart());
        assertEquals(goal, maze.getGoal());

        // Cell status queries
        assertTrue(maze.isOpen(start));
        assertTrue(maze.isOpen(1, 1));
        assertFalse(maze.isWall(start));
        assertFalse(maze.isWall(1, 1));
        assertEquals(CellType.OPEN, maze.getCellType(start));
        assertEquals(CellType.OPEN, maze.getCellType(1, 1));

        assertTrue(maze.isWall(0, 0));
        assertTrue(maze.isWall(new Position(0, 0)));
        assertFalse(maze.isOpen(0, 0));
        assertFalse(maze.isOpen(new Position(0, 0)));
        assertEquals(CellType.WALL, maze.getCellType(0, 0));
        assertEquals(CellType.WALL, maze.getCellType(new Position(0, 0)));

        // In bounds queries
        assertTrue(maze.isInBounds(start));
        assertTrue(maze.isInBounds(0, 0));
        assertTrue(maze.isInBounds(4, 4));
        assertFalse(maze.isInBounds(-1, 0));
        assertFalse(maze.isInBounds(0, -1));
        assertFalse(maze.isInBounds(5, 5));
        assertFalse(maze.isInBounds(new Position(-1, 2)));
        assertFalse(maze.isInBounds((Position) null));
    }

    @Test
    @Tag("tier1")
    @DisplayName("F1-T1-06: Passable neighbors return orthogonal OPEN cells in exact order UP, DOWN, LEFT, RIGHT")
    void testPassableNeighborsDeterministicOrder() {
        // Construct 5x5 grid with perimeter walls and all interior open
        CellType[][] grid = createValidGrid(5, 5);
        // Cell (2, 2):
        // UP: (1, 2) -> set to WALL
        // DOWN: (3, 2) -> keep OPEN
        // LEFT: (2, 1) -> set to WALL
        // RIGHT: (2, 3) -> keep OPEN
        grid[1][2] = CellType.WALL;
        grid[2][1] = CellType.WALL;

        Maze maze = new Maze(5, 5, grid, new Position(1, 1), new Position(3, 3));
        Position center = new Position(2, 2);

        List<Position> neighbors = maze.getPassableNeighbors(center);
        assertEquals(List.of(new Position(3, 2), new Position(2, 3)), neighbors);
        assertEquals(neighbors, maze.getOrthogonalNeighbors(center));

        // Ensure list is unmodifiable
        assertThrows(UnsupportedOperationException.class, () -> neighbors.add(new Position(0, 0)));

        // Test with all 4 directions open around (2, 2)
        CellType[][] allOpenGrid = createValidGrid(5, 5);
        Maze allOpenMaze = new Maze(5, 5, allOpenGrid, new Position(1, 1), new Position(3, 3));
        List<Position> allFour = allOpenMaze.getPassableNeighbors(center);
        assertEquals(List.of(
                new Position(1, 2), // UP
                new Position(3, 2), // DOWN
                new Position(2, 1), // LEFT
                new Position(2, 3)  // RIGHT
        ), allFour, "Neighbors must follow strict order UP, DOWN, LEFT, RIGHT");

        // Out of bounds queries return empty list
        assertTrue(maze.getPassableNeighbors(new Position(-1, 0)).isEmpty());
        assertTrue(maze.getPassableNeighbors(new Position(10, 10)).isEmpty());

        // Null position throws NullPointerException
        assertThrows(NullPointerException.class, () -> maze.getPassableNeighbors(null));
        assertThrows(NullPointerException.class, () -> maze.getOrthogonalNeighbors(null));
    }

    @Test
    @Tag("tier1")
    @DisplayName("F1-T1-07: Modifying caller array or grid copy does not affect internal Maze state")
    void testImmutabilityAndDefensiveCopy() {
        CellType[][] sourceGrid = createValidGrid(5, 5);
        Position start = new Position(1, 1);
        Position goal = new Position(3, 3);

        Maze maze = new Maze(5, 5, sourceGrid, start, goal);

        // Mutate caller's original grid
        sourceGrid[1][1] = CellType.WALL;
        assertEquals(CellType.OPEN, maze.getCellType(1, 1), "Mutating source array must not affect Maze state");
        assertTrue(maze.isOpen(1, 1));

        // Mutate grid copy returned from accessor
        CellType[][] copy = maze.getGridCopy();
        copy[3][3] = CellType.WALL;
        assertEquals(CellType.OPEN, maze.getCellType(3, 3), "Mutating getGridCopy() array must not affect Maze state");
        assertTrue(maze.isOpen(3, 3));
    }

    @Test
    @Tag("tier1")
    @DisplayName("F1-T1-08: MazeDimensions presets and validation helper accurately classify dimensions")
    void testMazeDimensionsPresetsAndValidationHelper() {
        // Presets validation
        assertTrue(MazeDimensions.isValid(15, 15));
        assertTrue(MazeDimensions.isValid(31, 31));
        assertTrue(MazeDimensions.isValid(51, 51));
        assertTrue(MazeDimensions.isValid(101, 101));

        assertEquals(15, MazeDimensions.SMALL_ROWS);
        assertEquals(15, MazeDimensions.SMALL_COLS);
        assertEquals(31, MazeDimensions.MEDIUM_ROWS);
        assertEquals(31, MazeDimensions.MEDIUM_COLS);
        assertEquals(51, MazeDimensions.LARGE_ROWS);
        assertEquals(51, MazeDimensions.LARGE_COLS);
        assertEquals(101, MazeDimensions.XLARGE_ROWS);
        assertEquals(101, MazeDimensions.XLARGE_COLS);

        assertDoesNotThrow(() -> MazeDimensions.validateDimensions(MazeDimensions.SMALL_ROWS, MazeDimensions.SMALL_COLS));
        assertDoesNotThrow(() -> MazeDimensions.validateDimensions(MazeDimensions.MEDIUM_ROWS, MazeDimensions.MEDIUM_COLS));
        assertDoesNotThrow(() -> MazeDimensions.validateDimensions(MazeDimensions.LARGE_ROWS, MazeDimensions.LARGE_COLS));
        assertDoesNotThrow(() -> MazeDimensions.validateDimensions(MazeDimensions.XLARGE_ROWS, MazeDimensions.XLARGE_COLS));

        // Invalid dimension checks
        assertFalse(MazeDimensions.isValid(14, 15));
        assertFalse(MazeDimensions.isValid(15, 14));
        assertFalse(MazeDimensions.isValid(2, 2));
        assertFalse(MazeDimensions.isValid(0, 5));
        assertFalse(MazeDimensions.isValid(-3, -3));
    }

    @ParameterizedTest(name = "Even dimension ({0}x{1}) rejected")
    @Tag("tier2")
    @CsvSource({"4, 5", "5, 4", "4, 4", "10, 10", "30, 31"})
    @DisplayName("F1-T2-04: Even row count or even column count throws IllegalArgumentException")
    void testEvenDimensionsRejected(int rows, int cols) {
        assertThrows(IllegalArgumentException.class, () -> MazeDimensions.validateDimensions(rows, cols));
        assertFalse(MazeDimensions.isValid(rows, cols));

        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                grid[r][c] = (r == 0 || r == rows - 1 || c == 0 || c == cols - 1) ? CellType.WALL : CellType.OPEN;
            }
        }
        assertThrows(IllegalArgumentException.class, () ->
                new Maze(rows, cols, grid, new Position(1, 1), new Position(Math.min(rows - 2, 1), Math.min(cols - 2, 1))));
    }

    @ParameterizedTest(name = "Sub-minimum dimension ({0}x{1}) rejected")
    @Tag("tier2")
    @CsvSource({"1, 1", "2, 3", "3, 2", "0, 5", "-3, 5"})
    @DisplayName("F1-T2-05: Dimensions less than 3x3 are rejected with IllegalArgumentException")
    void testSubMinimumDimensionsRejected(int rows, int cols) {
        assertThrows(IllegalArgumentException.class, () -> MazeDimensions.validateDimensions(rows, cols));
        assertFalse(MazeDimensions.isValid(rows, cols));

        if (rows > 0 && cols > 0) {
            CellType[][] grid = new CellType[rows][cols];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    grid[r][c] = CellType.OPEN;
                }
            }
            assertThrows(IllegalArgumentException.class, () ->
                    new Maze(rows, cols, grid, new Position(0, 0), new Position(0, 0)));
        }
    }

    @Test
    @Tag("tier2")
    @DisplayName("F1-T2-06: Breaching top, bottom, left, or right perimeter walls throws IllegalArgumentException")
    void testPerimeterWallBreachesRejected() {
        Position start = new Position(1, 1);
        Position goal = new Position(3, 3);

        // (a) Breach top wall at (0, 2)
        CellType[][] topBreach = createValidGrid(5, 5);
        topBreach[0][2] = CellType.OPEN;
        assertThrows(IllegalArgumentException.class, () -> new Maze(5, 5, topBreach, start, goal),
                "Opening top wall must throw IllegalArgumentException");

        // (b) Breach bottom wall at (4, 2)
        CellType[][] bottomBreach = createValidGrid(5, 5);
        bottomBreach[4][2] = CellType.OPEN;
        assertThrows(IllegalArgumentException.class, () -> new Maze(5, 5, bottomBreach, start, goal),
                "Opening bottom wall must throw IllegalArgumentException");

        // (c) Breach left wall at (2, 0)
        CellType[][] leftBreach = createValidGrid(5, 5);
        leftBreach[2][0] = CellType.OPEN;
        assertThrows(IllegalArgumentException.class, () -> new Maze(5, 5, leftBreach, start, goal),
                "Opening left wall must throw IllegalArgumentException");

        // (d) Breach right wall at (2, 4)
        CellType[][] rightBreach = createValidGrid(5, 5);
        rightBreach[2][4] = CellType.OPEN;
        assertThrows(IllegalArgumentException.class, () -> new Maze(5, 5, rightBreach, start, goal),
                "Opening right wall must throw IllegalArgumentException");
    }

    @Test
    @Tag("tier2")
    @DisplayName("F1-T2-07: Start or goal placed on WALL or out of bounds throws IllegalArgumentException")
    void testStartOrGoalInvalidThrowsException() {
        CellType[][] grid = createValidGrid(5, 5);

        // (a) Start on WALL (0, 1)
        assertThrows(IllegalArgumentException.class, () ->
                new Maze(5, 5, grid, new Position(0, 1), new Position(3, 3)),
                "Start on perimeter wall must throw IllegalArgumentException");

        // (b) Goal on WALL (4, 3)
        assertThrows(IllegalArgumentException.class, () ->
                new Maze(5, 5, grid, new Position(1, 1), new Position(4, 3)),
                "Goal on perimeter wall must throw IllegalArgumentException");

        // (c) Start out of bounds (-1, 1)
        assertThrows(IllegalArgumentException.class, () ->
                new Maze(5, 5, grid, new Position(-1, 1), new Position(3, 3)),
                "Negative start coordinates must throw IllegalArgumentException");

        // (d) Goal out of bounds (5, 5)
        assertThrows(IllegalArgumentException.class, () ->
                new Maze(5, 5, grid, new Position(1, 1), new Position(5, 5)),
                "Out-of-bounds goal coordinates must throw IllegalArgumentException");
    }

    @Test
    @Tag("tier2")
    @DisplayName("F1-T2-08: Null arguments or non-rectangular grid matrices throw exception")
    void testNullArgumentsAndRaggedGridRejected() {
        CellType[][] grid = createValidGrid(5, 5);
        Position start = new Position(1, 1);
        Position goal = new Position(3, 3);

        // (a) Null grid -> NullPointerException
        assertThrows(NullPointerException.class, () -> new Maze(5, 5, null, start, goal));

        // (b) Null grid row -> NullPointerException
        CellType[][] nullRowGrid = createValidGrid(5, 5);
        nullRowGrid[1] = null;
        assertThrows(NullPointerException.class, () -> new Maze(5, 5, nullRowGrid, start, goal));

        // (c) Ragged row length -> IllegalArgumentException
        CellType[][] raggedGrid = createValidGrid(5, 5);
        raggedGrid[1] = new CellType[]{CellType.WALL, CellType.OPEN}; // length 2 != 5
        assertThrows(IllegalArgumentException.class, () -> new Maze(5, 5, raggedGrid, start, goal));

        // (d) Null start -> NullPointerException
        assertThrows(NullPointerException.class, () -> new Maze(5, 5, grid, null, goal));

        // (e) Null goal -> NullPointerException
        assertThrows(NullPointerException.class, () -> new Maze(5, 5, grid, start, null));

        // (f) Grid row count mismatch -> IllegalArgumentException
        CellType[][] shortGrid = createValidGrid(3, 5);
        assertThrows(IllegalArgumentException.class, () -> new Maze(5, 5, shortGrid, start, goal));

        // (g) Null cell in grid -> NullPointerException
        CellType[][] nullCellGrid = createValidGrid(5, 5);
        nullCellGrid[1][1] = null;
        assertThrows(NullPointerException.class, () -> new Maze(5, 5, nullCellGrid, start, goal));
    }
}
