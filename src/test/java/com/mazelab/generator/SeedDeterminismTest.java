package com.mazelab.generator;

import com.mazelab.model.Maze;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Feature F2: Seed Determinism & Topology Diversity Tests")
class SeedDeterminismTest {

    private final RandomizedDfsGenerator generator = new RandomizedDfsGenerator();

    @ParameterizedTest(name = "Seed {0} reproduces bit-identical maze layout")
    @Tag("tier1")
    @ValueSource(longs = {0L, 42L, 123456789L, -987654321L, Long.MAX_VALUE, Long.MIN_VALUE})
    @DisplayName("F2-T1-04: Identical seed and dimensions produce bit-identical maze layouts")
    void testDeterminismWithIdenticalSeed(long seed) {
        int rows = 31;
        int cols = 31;

        Maze mazeA = generator.generate(rows, cols, seed);
        Maze mazeB = generator.generate(rows, cols, seed);

        assertEquals(mazeA.getRows(), mazeB.getRows());
        assertEquals(mazeA.getCols(), mazeB.getCols());
        assertEquals(mazeA.getStart(), mazeB.getStart());
        assertEquals(mazeA.getGoal(), mazeB.getGoal());

        // Cell-for-cell bit-identical assertion
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                assertEquals(
                        mazeA.getCellType(r, c),
                        mazeB.getCellType(r, c),
                        "Mismatch at cell (" + r + ", " + c + ") for seed " + seed
                );
            }
        }
    }

    @Test
    @Tag("tier1")
    @DisplayName("F2-T1-05: Different seeds produce statistically distinct maze layouts")
    void testSeedVariationProducesDistinctMazes() {
        int rows = 31;
        int cols = 31;

        Maze maze1 = generator.generate(rows, cols, 42L);
        Maze maze2 = generator.generate(rows, cols, 99L);

        int differingCells = 0;
        for (int r = 1; r < rows - 1; r++) {
            for (int c = 1; c < cols - 1; c++) {
                if (maze1.getCellType(r, c) != maze2.getCellType(r, c)) {
                    differingCells++;
                }
            }
        }

        assertTrue(differingCells > 50,
                "Differing seeds must produce distinct layouts, found differing cell count: " + differingCells);
    }

    @Test
    @Tag("tier1")
    @DisplayName("F2-T1-06: Separate generator instances produce identical maze given same seed")
    void testReproducibilityAcrossMultipleInstances() {
        RandomizedDfsGenerator gen1 = new RandomizedDfsGenerator();
        RandomizedDfsGenerator gen2 = new RandomizedDfsGenerator();

        Maze maze1 = gen1.generate(25, 25, 777L);
        Maze maze2 = gen2.generate(25, 25, 777L);

        assertEquals(maze1.getRows(), maze2.getRows());
        assertEquals(maze1.getCols(), maze2.getCols());
        for (int r = 0; r < 25; r++) {
            for (int c = 0; c < 25; c++) {
                assertEquals(maze1.getCellType(r, c), maze2.getCellType(r, c),
                        "Instance mismatch at (" + r + ", " + c + ")");
            }
        }
    }

    @Test
    @Tag("tier2")
    @DisplayName("F2-T2-06: 10 distinct seeds produce 10 mutually non-identical topologies")
    void testMultiSeedTopologyDiversityDistribution() {
        int count = 10;
        int rows = 25;
        int cols = 25;
        Maze[] mazes = new Maze[count];

        for (int i = 0; i < count; i++) {
            mazes[i] = generator.generate(rows, cols, 101L + i);
        }

        // Verify all pairwise comparisons are non-identical
        for (int i = 0; i < count; i++) {
            for (int j = i + 1; j < count; j++) {
                assertFalse(
                        Arrays.deepEquals(mazes[i].getGridCopy(), mazes[j].getGridCopy()),
                        "Seeds " + (101L + i) + " and " + (101L + j) + " unexpectedly generated identical grids"
                );
            }
        }
    }

    @Test
    @Tag("tier2")
    @DisplayName("F2-T2-07: Determinism holds under elongated aspect ratios")
    void testSeedDeterminismAcrossAsymmetricRatios() {
        long seed = 55555L;

        // Wide ratio (15x45)
        Maze wide1 = generator.generate(15, 45, seed);
        Maze wide2 = generator.generate(15, 45, seed);
        for (int r = 0; r < 15; r++) {
            for (int c = 0; c < 45; c++) {
                assertEquals(wide1.getCellType(r, c), wide2.getCellType(r, c));
            }
        }

        // Tall ratio (45x15)
        Maze tall1 = generator.generate(45, 15, seed);
        Maze tall2 = generator.generate(45, 15, seed);
        for (int r = 0; r < 45; r++) {
            for (int c = 0; c < 15; c++) {
                assertEquals(tall1.getCellType(r, c), tall2.getCellType(r, c));
            }
        }
    }
}
