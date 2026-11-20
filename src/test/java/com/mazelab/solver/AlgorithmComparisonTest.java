package com.mazelab.solver;

import com.mazelab.event.EventType;
import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Feature F7: Algorithm Comparison & Optimality Parity Test Suite")
class AlgorithmComparisonTest {

    private BreadthFirstSearch bfs;
    private DepthFirstSearch dfs;
    private AStarSearch astar;

    @BeforeEach
    void setUp() {
        bfs = new BreadthFirstSearch();
        dfs = new DepthFirstSearch();
        astar = new AStarSearch();
    }

    private void assertValidContiguousPath(Maze maze, List<Position> path) {
        assertNotNull(path, "Path must not be null");
        assertFalse(path.isEmpty(), "Path must not be empty");
        for (Position pos : path) {
            assertTrue(maze.isInBounds(pos), "Path position " + pos + " must be in bounds");
            assertTrue(maze.isOpen(pos), "Path position " + pos + " must be OPEN");
        }
        for (int i = 0; i < path.size() - 1; i++) {
            Position current = path.get(i);
            Position next = path.get(i + 1);
            assertEquals(1, current.manhattanDistanceTo(next),
                    "Consecutive path positions must have orthogonal Manhattan distance 1");
        }
    }

    @Nested
    @DisplayName("Tier 1: Feature Coverage Tests")
    class Tier1FeatureTests {

        @Test
        @DisplayName("F7-T1-01: BFS and A* path length parity across multiple seeds")
        void testBfsAndAStarPathLengthParityAcrossMultipleSeeds() {
            long[] seeds = {1L, 42L, 999L, 12345L, 987654321L};
            for (long seed : seeds) {
                Maze maze = MazeTestFixtures.createGeneratedMaze(21, 21, seed);

                SearchResult bfsResult = bfs.solve(maze);
                SearchResult astarResult = astar.solve(maze);

                assertTrue(bfsResult.pathFound(), "BFS must solve maze with seed " + seed);
                assertTrue(astarResult.pathFound(), "A* must solve maze with seed " + seed);
                assertEquals(bfsResult.getPathLength(), astarResult.getPathLength(),
                        "BFS and A* must return identical optimal shortest path lengths for seed " + seed);
            }
        }

        @Test
        @DisplayName("F7-T1-02: Fair comparison maze snapshot immutability")
        void testFairComparisonMazeSnapshotImmutability() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 42L);
            CellType[][] initialGrid = maze.getGridCopy();
            Position initialStart = maze.getStart();
            Position initialGoal = maze.getGoal();

            SearchResult firstBfs = bfs.solve(maze);
            SearchResult dfsRes = dfs.solve(maze);
            SearchResult astarRes = astar.solve(maze);
            SearchResult secondBfs = bfs.solve(maze);

            // Assert internal state remains unmutated
            assertEquals(initialStart, maze.getStart(), "Start position must remain unchanged");
            assertEquals(initialGoal, maze.getGoal(), "Goal position must remain unchanged");
            CellType[][] afterGrid = maze.getGridCopy();
            for (int r = 0; r < maze.getRows(); r++) {
                assertArrayEquals(initialGrid[r], afterGrid[r], "Row " + r + " must be bit-identical");
            }

            // Assert consecutive BFS runs on the snapshot produce bit-identical results
            assertEquals(firstBfs.path(), secondBfs.path(), "Subsequent BFS run must produce identical path");
            assertEquals(firstBfs.exploredCount(), secondBfs.exploredCount(), "Explored count must match");
        }

        @Test
        @DisplayName("F7-T1-03: A* explores fewer or equal cells than BFS on open grid")
        void testAStarExploresFewerOrEqualCellsThanBfsOnOpenGrid() {
            Maze room = MazeTestFixtures.createOpenRoomMaze(15);

            SearchResult bfsRes = bfs.solve(room);
            SearchResult astarRes = astar.solve(room);

            assertEquals(24, bfsRes.getPathLength());
            assertEquals(24, astarRes.getPathLength());
            assertEquals(bfsRes.getPathLength(), astarRes.getPathLength(),
                    "Both must find optimal shortest path of length 24");
            assertTrue(astarRes.exploredCount() < bfsRes.exploredCount(),
                    "A* should explore fewer cells than BFS in open grid due to Manhattan heuristic guidance");
        }

        @Test
        @DisplayName("F7-T1-04: DFS path validity and optimality lower bound")
        void testDfsPathValidityAndOptimalityLowerBound() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 333L);

            SearchResult bfsRes = bfs.solve(maze);
            SearchResult astarRes = astar.solve(maze);
            SearchResult dfsRes = dfs.solve(maze);

            assertTrue(dfsRes.pathFound(), "DFS must find a path");
            assertValidContiguousPath(maze, dfsRes.path());
            assertEquals(bfsRes.getPathLength(), astarRes.getPathLength(), "BFS and A* must match");
            assertTrue(dfsRes.getPathLength() >= bfsRes.getPathLength(),
                    "DFS path length must be >= optimal shortest path length");
        }

        @Test
        @DisplayName("F7-T1-05: All algorithms agree on solvable status across distinct topologies")
        void testAllAlgorithmsAgreeOnSolvableStatus() {
            Maze[] mazes = {
                    MazeTestFixtures.createCorridorMaze(7),
                    MazeTestFixtures.createBranchingMaze(),
                    MazeTestFixtures.createOpenRoomMaze(9),
                    MazeTestFixtures.createCyclicMaze(),
                    MazeTestFixtures.createGeneratedMaze(11, 11, 888L)
            };

            for (int i = 0; i < mazes.length; i++) {
                Maze maze = mazes[i];
                SearchResult rBfs = bfs.solve(maze);
                SearchResult rDfs = dfs.solve(maze);
                SearchResult rAstar = astar.solve(maze);

                assertTrue(rBfs.pathFound(), "BFS must find path in maze " + i);
                assertTrue(rDfs.pathFound(), "DFS must find path in maze " + i);
                assertTrue(rAstar.pathFound(), "A* must find path in maze " + i);
            }
        }
    }

    @Nested
    @DisplayName("Tier 2: Boundary & Corner Cases")
    class Tier2BoundaryTests {

        @Test
        @DisplayName("F7-T2-01: Parity on start equals goal across all algorithms")
        void testParityOnStartEqualsGoal() {
            Maze maze = MazeTestFixtures.createOpenRoomMaze(5);
            Position samePos = new Position(1, 1);

            SearchResult rBfs = bfs.solve(maze, samePos, samePos);
            SearchResult rDfs = dfs.solve(maze, samePos, samePos);
            SearchResult rAstar = astar.solve(maze, samePos, samePos);

            assertTrue(rBfs.pathFound());
            assertTrue(rDfs.pathFound());
            assertTrue(rAstar.pathFound());

            assertEquals(0, rBfs.getPathLength());
            assertEquals(0, rDfs.getPathLength());
            assertEquals(0, rAstar.getPathLength());

            assertEquals(List.of(samePos), rBfs.path());
            assertEquals(List.of(samePos), rDfs.path());
            assertEquals(List.of(samePos), rAstar.path());

            assertEquals(1, rBfs.exploredCount());
            assertEquals(1, rDfs.exploredCount());
            assertEquals(1, rAstar.exploredCount());
        }

        @Test
        @DisplayName("F7-T2-02: Parity on unreachable goal solid wall partition")
        void testParityOnUnreachableGoalSolidWallPartition() {
            Maze walled = MazeTestFixtures.createWalledOffGoalMaze(7, 7);

            SearchResult rBfs = bfs.solve(walled);
            SearchResult rDfs = dfs.solve(walled);
            SearchResult rAstar = astar.solve(walled);

            assertFalse(rBfs.pathFound());
            assertFalse(rDfs.pathFound());
            assertFalse(rAstar.pathFound());

            assertEquals(0, rBfs.getPathLength());
            assertEquals(0, rDfs.getPathLength());
            assertEquals(0, rAstar.getPathLength());

            assertEquals(EventType.NO_PATH_FOUND, rBfs.events().get(rBfs.events().size() - 1).type());
            assertEquals(EventType.NO_PATH_FOUND, rDfs.events().get(rDfs.events().size() - 1).type());
            assertEquals(EventType.NO_PATH_FOUND, rAstar.events().get(rAstar.events().size() - 1).type());
        }

        @Test
        @DisplayName("F7-T2-03: Parity on single corridor maze where all algorithms produce identical paths")
        void testParityOnSingleCorridorMazeAllIdentical() {
            Maze corridor = MazeTestFixtures.createCorridorMaze(9);

            SearchResult rBfs = bfs.solve(corridor);
            SearchResult rDfs = dfs.solve(corridor);
            SearchResult rAstar = astar.solve(corridor);

            assertEquals(rBfs.path(), rDfs.path(), "BFS and DFS must produce identical path in 1D corridor");
            assertEquals(rBfs.path(), rAstar.path(), "BFS and A* must produce identical path in 1D corridor");
            assertEquals(rBfs.getPathLength(), rDfs.getPathLength());
            assertEquals(rBfs.getPathLength(), rAstar.getPathLength());
        }

        @Test
        @DisplayName("F7-T2-04: Parity on worst-case A* cul-de-sac trap maze")
        void testParityOnWorstCaseAStarHeuristicTrap() {
            Maze trap = MazeTestFixtures.createCulDeSacMaze();

            SearchResult rBfs = bfs.solve(trap);
            SearchResult rAstar = astar.solve(trap);

            assertTrue(rBfs.pathFound());
            assertTrue(rAstar.pathFound());
            assertEquals(rBfs.getPathLength(), rAstar.getPathLength(),
                    "A* must find optimal path matching BFS even when heuristic pulls towards cul-de-sac");
        }

        @Test
        @DisplayName("F7-T2-05: Concurrent execution thread safety on shared maze snapshot")
        void testConcurrentExecutionThreadSafetyOnSharedMaze() {
            Maze sharedMaze = MazeTestFixtures.createGeneratedMaze(21, 21, 5555L);

            assertDoesNotThrow(() -> {
                CompletableFuture<SearchResult> f1 = CompletableFuture.supplyAsync(() -> bfs.solve(sharedMaze));
                CompletableFuture<SearchResult> f2 = CompletableFuture.supplyAsync(() -> dfs.solve(sharedMaze));
                CompletableFuture<SearchResult> f3 = CompletableFuture.supplyAsync(() -> astar.solve(sharedMaze));

                CompletableFuture.allOf(f1, f2, f3).get(5, TimeUnit.SECONDS);

                SearchResult rBfs = f1.get();
                SearchResult rDfs = f2.get();
                SearchResult rAstar = f3.get();

                assertTrue(rBfs.pathFound());
                assertTrue(rDfs.pathFound());
                assertTrue(rAstar.pathFound());
                assertEquals(rBfs.getPathLength(), rAstar.getPathLength());
            });
        }
    }
}
