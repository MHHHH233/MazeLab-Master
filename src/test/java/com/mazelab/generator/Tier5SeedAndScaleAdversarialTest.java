package com.mazelab.generator;

import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.DepthFirstSearch;
import com.mazelab.solver.SearchResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Tier 5 Adversarial Hardening: Engine, PRNG Seeds & Extreme Scale Tests")
@Tag("tier5")
public class Tier5SeedAndScaleAdversarialTest {

    private final RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
    private final BreadthFirstSearch bfs = new BreadthFirstSearch();
    private final DepthFirstSearch dfs = new DepthFirstSearch();
    private final AStarSearch astar = new AStarSearch();

    @ParameterizedTest(name = "64-bit seed edge case: {0}")
    @ValueSource(longs = {
            Long.MIN_VALUE,
            Long.MIN_VALUE + 1,
            -1L,
            0L,
            1L,
            Long.MAX_VALUE - 1,
            Long.MAX_VALUE,
            0x5555555555555555L,
            0xAAAAAAAAAAAAAAAAL,
            0x00000000FFFFFFFFL,
            0xFFFFFFFF00000000L
    })
    @DisplayName("T5-01: 64-bit boundary seeds reproduce bit-identical mazes with full connectivity")
    void testSixtyFourBitSeedEdgeCases(long seed) {
        int rows = 21;
        int cols = 21;

        Maze m1 = generator.generate(rows, cols, seed);
        Maze m2 = generator.generate(rows, cols, seed);

        // Bitwise determinism
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                assertEquals(m1.getCellType(r, c), m2.getCellType(r, c),
                        "Cell mismatch at (" + r + ", " + c + ") for seed " + seed);
            }
        }

        // Connectivity preservation
        SearchResult res = bfs.solve(m1);
        assertTrue(res.pathFound(), "Seed " + seed + " failed to generate reachable maze");
        assertTrue(res.getPathLength() > 0, "Path length must be positive");
    }

    @Test
    @DisplayName("T5-02: PRNG 48-bit LCG aliasing invariant: seeds with identical lower 48 bits produce identical mazes")
    void testPrngFortyEightBitSeedAliasing() {
        int rows = 25;
        int cols = 25;

        // Long.MIN_VALUE has lower 48 bits == 0, identical to 0L
        Maze mZero = generator.generate(rows, cols, 0L);
        Maze mMin = generator.generate(rows, cols, Long.MIN_VALUE);
        assertTrue(Arrays.deepEquals(mZero.getGridCopy(), mMin.getGridCopy()),
                "java.util.Random masks seed to 48-bits: 0L and Long.MIN_VALUE must produce identical grids");

        // Long.MAX_VALUE has lower 48 bits all 1s, identical to -1L
        Maze mNegOne = generator.generate(rows, cols, -1L);
        Maze mMax = generator.generate(rows, cols, Long.MAX_VALUE);
        assertTrue(Arrays.deepEquals(mNegOne.getGridCopy(), mMax.getGridCopy()),
                "java.util.Random masks seed to 48-bits: -1L and Long.MAX_VALUE must produce identical grids");

        // Seed 42 and Seed 42 ^ (1 << 48) differ only at bit 48
        Maze m42 = generator.generate(rows, cols, 42L);
        Maze m42Aliased = generator.generate(rows, cols, 42L ^ (1L << 48));
        assertTrue(Arrays.deepEquals(m42.getGridCopy(), m42Aliased.getGridCopy()),
                "Seeds differing only above bit 47 must produce identical layouts in java.util.Random");
    }

    @Test
    @DisplayName("T5-03: Minimum 3x3 dimension produces valid single-chamber maze with Start==Goal")
    void testMinimumThreeByThreeMaze() {
        Maze m3x3 = generator.generate(3, 3, 12345L);

        assertEquals(3, m3x3.getRows());
        assertEquals(3, m3x3.getCols());
        assertEquals(new Position(1, 1), m3x3.getStart());
        assertEquals(new Position(1, 1), m3x3.getGoal());
        assertTrue(m3x3.isOpen(1, 1));

        // Perimeter walls
        for (int r = 0; r < 3; r++) {
            for (int c = 0; c < 3; c++) {
                if (r == 1 && c == 1) continue;
                assertTrue(m3x3.isWall(r, c));
            }
        }

        SearchResult rBfs = bfs.solve(m3x3);
        SearchResult rDfs = dfs.solve(m3x3);
        SearchResult rAstar = astar.solve(m3x3);

        assertTrue(rBfs.pathFound());
        assertTrue(rDfs.pathFound());
        assertTrue(rAstar.pathFound());

        assertEquals(0, rBfs.getPathLength());
        assertEquals(0, rDfs.getPathLength());
        assertEquals(0, rAstar.getPathLength());

        assertEquals(1, rBfs.exploredCount());
        assertEquals(1, rDfs.exploredCount());
        assertEquals(1, rAstar.exploredCount());
    }

    @Test
    @DisplayName("T5-04: Ultra-narrow elongated strip mazes (3x101 and 101x3)")
    void testUltraNarrowCorridors() {
        // Horizontal 3x101 strip
        Maze hStrip = generator.generate(3, 101, 777L);
        SearchResult rH = bfs.solve(hStrip);
        assertTrue(rH.pathFound());
        assertEquals(98, rH.getPathLength(), "Corridor length between (1,1) and (1,99) must be 98");

        // Vertical 101x3 strip
        Maze vStrip = generator.generate(101, 3, 777L);
        SearchResult rV = bfs.solve(vStrip);
        assertTrue(rV.pathFound());
        assertEquals(98, rV.getPathLength(), "Corridor length between (1,1) and (99,1) must be 98");
    }

    @ParameterizedTest(name = "Extreme scale {0}x{0} spanning tree and heap safety")
    @ValueSource(ints = {101, 201, 301})
    @DisplayName("T5-05: Extreme grid scales preserve spanning tree open cell invariant (2*H*W - 1)")
    void testExtremeScaleSpanningTreeInvariant(int dim) {
        Maze maze = generator.generate(dim, dim, 9999L);

        int logicalH = (dim - 1) / 2;
        int logicalW = (dim - 1) / 2;
        int expectedOpen = 2 * logicalH * logicalW - 1;

        int actualOpen = 0;
        for (int r = 0; r < dim; r++) {
            for (int c = 0; c < dim; c++) {
                if (maze.isOpen(r, c)) {
                    actualOpen++;
                }
            }
        }

        assertEquals(expectedOpen, actualOpen,
                "Spanning tree open cell count must strictly equal 2*H*W - 1 on " + dim + "x" + dim);
    }

    @Test
    @DisplayName("T5-06: 201x201 scale solver performance and optimality match")
    void testTwoHundredByTwoHundredScaleSolvers() {
        Maze maze = generator.generate(201, 201, 424242L);

        SearchResult bfsRes = bfs.solve(maze);
        SearchResult astarRes = astar.solve(maze);
        SearchResult dfsRes = dfs.solve(maze);

        assertTrue(bfsRes.pathFound());
        assertTrue(astarRes.pathFound());
        assertTrue(dfsRes.pathFound());

        assertEquals(bfsRes.getPathLength(), astarRes.getPathLength(),
                "BFS and A* must return identical optimal shortest path on 201x201");
        assertTrue(dfsRes.getPathLength() >= bfsRes.getPathLength(),
                "DFS path must be greater than or equal to optimal shortest path");
    }
}
