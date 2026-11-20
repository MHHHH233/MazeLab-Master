package com.mazelab.generator;

import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Feature F2: Randomized DFS Generator Unit Tests")
class RandomizedDfsGeneratorTest {

    private final RandomizedDfsGenerator generator = new RandomizedDfsGenerator();

    @Test
    @Tag("tier1")
    @DisplayName("F2-T1-01: Generated maze assigns start at (1, 1) and goal at (rows-2, cols-2)")
    void testDefaultStartAndGoalPlacement() {
        int rows = 21;
        int cols = 35;
        Maze maze = generator.generate(rows, cols, 42L);

        assertEquals(new Position(1, 1), maze.getStart());
        assertEquals(new Position(19, 33), maze.getGoal());

        assertTrue(maze.isOpen(maze.getStart()));
        assertTrue(maze.isOpen(maze.getGoal()));
        assertTrue(maze.isInBounds(maze.getStart()));
        assertTrue(maze.isInBounds(maze.getGoal()));
    }

    @Test
    @Tag("tier1")
    @DisplayName("F2-T1-02: All outer border cells in generated maze are strictly WALL")
    void testPerimeterWallsIntactInGeneratedMaze() {
        int rows = 25;
        int cols = 25;
        Maze maze = generator.generate(rows, cols, 999L);

        for (int c = 0; c < cols; c++) {
            assertTrue(maze.isWall(0, c), "Top perimeter wall breached at (0, " + c + ")");
            assertTrue(maze.isWall(rows - 1, c), "Bottom perimeter wall breached at (" + (rows - 1) + ", " + c + ")");
        }
        for (int r = 0; r < rows; r++) {
            assertTrue(maze.isWall(r, 0), "Left perimeter wall breached at (" + r + ", 0)");
            assertTrue(maze.isWall(r, cols - 1), "Right perimeter wall breached at (" + r + ", " + (cols - 1) + ")");
        }
    }

    @Test
    @Tag("tier1")
    @DisplayName("F2-T1-03: Every logical cell coordinate (2r+1, 2c+1) is carved OPEN")
    void testAllLogicalGridCellsCarvedOpen() {
        int rows = 21;
        int cols = 21;
        Maze maze = generator.generate(rows, cols, 314159L);

        int logicalRows = (rows - 1) / 2;
        int logicalCols = (cols - 1) / 2;
        assertEquals(10, logicalRows);
        assertEquals(10, logicalCols);

        for (int r = 0; r < logicalRows; r++) {
            for (int c = 0; c < logicalCols; c++) {
                int physRow = 2 * r + 1;
                int physCol = 2 * c + 1;
                assertTrue(maze.isOpen(physRow, physCol),
                        "Logical cell (" + physRow + ", " + physCol + ") must be OPEN");
            }
        }
    }

    @Test
    @Tag("tier2")
    @DisplayName("F2-T2-01: Minimal valid 3x3 maze generates cleanly with (1, 1) as start and goal")
    void testMinimal3x3MazeGeneration() {
        Maze maze = generator.generate(3, 3, 100L);

        assertEquals(3, maze.getRows());
        assertEquals(3, maze.getCols());
        assertEquals(new Position(1, 1), maze.getStart());
        assertEquals(new Position(1, 1), maze.getGoal());
        assertTrue(maze.isOpen(1, 1));

        // Perimeter cells are all walls
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                if (r == 1 && c == 1) {
                    assertTrue(maze.isOpen(r, c));
                } else {
                    assertTrue(maze.isWall(r, c), "Perimeter cell (" + r + ", " + c + ") must be WALL");
                }
            }
        }
    }

    @Test
    @Tag("tier2")
    @DisplayName("F2-T2-02: Asymmetric rectangular dimensions generate properly")
    void testNonSquareOddDimensions() {
        // Wide rectangle 15x35
        Maze mazeWide = generator.generate(15, 35, 77L);
        assertEquals(15, mazeWide.getRows());
        assertEquals(35, mazeWide.getCols());
        assertEquals(new Position(1, 1), mazeWide.getStart());
        assertEquals(new Position(13, 33), mazeWide.getGoal());
        assertTrue(mazeWide.isOpen(mazeWide.getStart()));
        assertTrue(mazeWide.isOpen(mazeWide.getGoal()));

        // Tall rectangle 35x15
        Maze mazeTall = generator.generate(35, 15, 77L);
        assertEquals(35, mazeTall.getRows());
        assertEquals(15, mazeTall.getCols());
        assertEquals(new Position(1, 1), mazeTall.getStart());
        assertEquals(new Position(33, 13), mazeTall.getGoal());
        assertTrue(mazeTall.isOpen(mazeTall.getStart()));
        assertTrue(mazeTall.isOpen(mazeTall.getGoal()));
    }

    @ParameterizedTest(name = "Invalid dimension ({0}x{1}) rejected by generator")
    @Tag("tier2")
    @CsvSource({"20, 21", "21, 20", "20, 20", "1, 1", "-5, 15", "0, 0"})
    @DisplayName("F2-T2-03: Generator rejects even, non-positive, or sub-minimum dimensions")
    void testInvalidDimensionsRejection(int rows, int cols) {
        assertThrows(IllegalArgumentException.class, () -> generator.generate(rows, cols, 1L));
    }

    @Test
    @Tag("tier2")
    @DisplayName("F2-T2-04: Large grids 101x101 and 201x201 generate iteratively without StackOverflowError within 1 second")
    @Timeout(value = 2, unit = TimeUnit.SECONDS)
    void testLargeGridStackSafetyAndPerformance() {
        // 101x101 grid (2,500 logical cells)
        long t0 = System.nanoTime();
        Maze maze101 = generator.generate(101, 101, 888L);
        long elapsed101 = System.nanoTime() - t0;
        assertNotNull(maze101);
        assertEquals(101, maze101.getRows());
        assertEquals(101, maze101.getCols());
        assertTrue(elapsed101 < 1_000_000_000L, "101x101 generation took longer than 1s: " + (elapsed101 / 1e6) + " ms");

        // 201x201 grid (10,000 logical cells)
        long t1 = System.nanoTime();
        Maze maze201 = generator.generate(201, 201, 999L);
        long elapsed201 = System.nanoTime() - t1;
        assertNotNull(maze201);
        assertEquals(201, maze201.getRows());
        assertEquals(201, maze201.getCols());
        assertTrue(elapsed201 < 1_000_000_000L, "201x201 generation took longer than 1s: " + (elapsed201 / 1e6) + " ms");
    }

    @ParameterizedTest(name = "Boundary seed {0} generates valid maze")
    @Tag("tier2")
    @ValueSource(longs = {0L, -1L, Long.MIN_VALUE, Long.MAX_VALUE})
    @DisplayName("F2-T2-05: Generator functions properly under extreme seed boundary values")
    void testExtremeSeedValues(long seed) {
        Maze maze = generator.generate(21, 21, seed);
        assertNotNull(maze);
        assertEquals(21, maze.getRows());
        assertEquals(21, maze.getCols());
        assertTrue(maze.isOpen(maze.getStart()));
        assertTrue(maze.isOpen(maze.getGoal()));
        assertTrue(maze.isWall(0, 0));
    }
}
