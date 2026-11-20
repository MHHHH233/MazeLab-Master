package com.mazelab.e2e;

import com.mazelab.event.EventType;
import com.mazelab.event.SearchEvent;
import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.DepthFirstSearch;
import com.mazelab.solver.MazeSolver;
import com.mazelab.solver.MazeTestFixtures;
import com.mazelab.solver.SearchResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("MazeLab Comprehensive E2E Integration Test Suite")
class MazeLabE2ETest {

    private static void assertValidContiguousPath(Maze maze, List<Position> path) {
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

    private static int countOpenCells(Maze maze) {
        int count = 0;
        for (int r = 0; r < maze.getRows(); r++) {
            for (int c = 0; c < maze.getCols(); c++) {
                if (maze.isOpen(r, c)) {
                    count++;
                }
            }
        }
        return count;
    }

    // =========================================================================
    // Nested Class 1: Feature F10 Comparison Metrics Tests (10 Tests)
    // =========================================================================
    @Nested
    @DisplayName("Feature F10: Comparison Dashboard & Metrics Tests")
    class FeatureF10ComparisonMetricsTests {

        private final BreadthFirstSearch bfs = new BreadthFirstSearch();
        private final DepthFirstSearch dfs = new DepthFirstSearch();
        private final AStarSearch astar = new AStarSearch();

        @Test
        @DisplayName("F10-T1-01: Fair comparison snapshot immutability on 31x31 maze")
        void testF10_T1_01_FairComparisonSnapshotImmutability() {
            RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
            Maze maze = generator.generate(31, 31, 42L);
            CellType[][] beforeSnapshot = maze.getGridCopy();
            Position beforeStart = maze.getStart();
            Position beforeGoal = maze.getGoal();

            SearchResult bfsRes = bfs.solve(maze);
            SearchResult dfsRes = dfs.solve(maze);
            SearchResult astarRes = astar.solve(maze);

            assertEquals(31, maze.getRows());
            assertEquals(31, maze.getCols());
            assertEquals(beforeStart, maze.getStart());
            assertEquals(beforeGoal, maze.getGoal());

            CellType[][] afterSnapshot = maze.getGridCopy();
            for (int r = 0; r < 31; r++) {
                assertArrayEquals(beforeSnapshot[r], afterSnapshot[r],
                        "Maze grid row " + r + " must remain strictly unmutated");
            }

            assertNotNull(bfsRes);
            assertNotNull(dfsRes);
            assertNotNull(astarRes);
        }

        @Test
        @DisplayName("F10-T1-02: SearchResult metrics completeness across all algorithms")
        void testF10_T1_02_SearchResultMetricsCompleteness() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 101L);
            List<SearchResult> results = List.of(
                    bfs.solve(maze),
                    dfs.solve(maze),
                    astar.solve(maze)
            );

            for (SearchResult res : results) {
                assertNotNull(res.algorithm());
                assertTrue(res.pathFound(), res.algorithm() + " must find path");
                assertNotNull(res.path());
                assertTrue(res.path().size() >= 2);
                assertEquals(maze.getStart(), res.path().get(0));
                assertEquals(maze.getGoal(), res.path().get(res.path().size() - 1));
                assertTrue(res.exploredCount() > 0);
                assertTrue(res.frontierCount() >= 0);
                assertTrue(res.durationNanos() > 0);
                assertEquals(res.durationNanos() / 1_000_000.0, res.getDurationMillis(), 1e-9);
                assertEquals(res.path().size() - 1, res.getPathLength());
                assertNotNull(res.events());
                assertTrue(res.events().size() >= 2);
            }
        }

        @Test
        @DisplayName("F10-T1-03: Comparison metrics tabular consistency invariants")
        void testF10_T1_03_ComparisonMetricsTabularConsistency() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(25, 25, 2024L);

            SearchResult bfsRes = bfs.solve(maze);
            SearchResult dfsRes = dfs.solve(maze);
            SearchResult astarRes = astar.solve(maze);

            int totalOpen = countOpenCells(maze);

            // 1. Optimality parity
            assertEquals(bfsRes.getPathLength(), astarRes.getPathLength(),
                    "BFS and A* path length must be strictly equal");

            // 2. DFS boundedness
            assertTrue(dfsRes.getPathLength() >= bfsRes.getPathLength(),
                    "DFS path length must be >= optimal path length");

            // 3. Heuristic exploration pruning
            assertTrue(astarRes.exploredCount() <= bfsRes.exploredCount(),
                    "A* explored count must be <= BFS explored count");

            // 4. Upper bounds
            assertTrue(bfsRes.exploredCount() <= totalOpen);
            assertTrue(astarRes.exploredCount() <= totalOpen);
            assertTrue(dfsRes.exploredCount() <= totalOpen);

            // 5. Lower bounds
            assertTrue(bfsRes.exploredCount() >= bfsRes.getPathLength() + 1);
            assertTrue(astarRes.exploredCount() >= astarRes.getPathLength() + 1);
            assertTrue(dfsRes.exploredCount() >= dfsRes.getPathLength() + 1);
        }

        record MetricRow(String algorithm, int pathLength, int exploredCount, int frontierCount, double durationMs) {}

        @Test
        @DisplayName("F10-T1-04: Chart data series extraction for UI rendering")
        void testF10_T1_04_ChartDataSeriesExtraction() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(21, 21, 555L);

            SearchResult bfsRes = bfs.solve(maze);
            SearchResult dfsRes = dfs.solve(maze);
            SearchResult astarRes = astar.solve(maze);

            Map<String, MetricRow> series = new HashMap<>();
            series.put("BFS", new MetricRow("BFS", bfsRes.getPathLength(), bfsRes.exploredCount(), bfsRes.frontierCount(), bfsRes.getDurationMillis()));
            series.put("DFS", new MetricRow("DFS", dfsRes.getPathLength(), dfsRes.exploredCount(), dfsRes.frontierCount(), dfsRes.getDurationMillis()));
            series.put("ASTAR", new MetricRow("ASTAR", astarRes.getPathLength(), astarRes.exploredCount(), astarRes.frontierCount(), astarRes.getDurationMillis()));

            assertEquals(3, series.size());
            for (String key : List.of("BFS", "DFS", "ASTAR")) {
                MetricRow row = series.get(key);
                assertNotNull(row);
                assertTrue(row.exploredCount() > 0);
                assertTrue(row.durationMs() >= 0.0);
                assertTrue(row.pathLength() > 0);
            }
        }

        @Test
        @DisplayName("F10-T1-05: Relative efficiency metric calculations (Reduction % and Overhead %)")
        void testF10_T1_05_RelativeEfficiencyMetricCalculations() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(35, 35, 888L);

            SearchResult bfsRes = bfs.solve(maze);
            SearchResult dfsRes = dfs.solve(maze);
            SearchResult astarRes = astar.solve(maze);

            double reductionPercentage = ((double) (bfsRes.exploredCount() - astarRes.exploredCount()) / bfsRes.exploredCount()) * 100.0;
            double pathOverheadPercentage = ((double) (dfsRes.getPathLength() - bfsRes.getPathLength()) / bfsRes.getPathLength()) * 100.0;

            assertTrue(reductionPercentage >= 0.0 && reductionPercentage <= 100.0,
                    "Search space reduction percentage should be in [0, 100], got: " + reductionPercentage);
            assertTrue(pathOverheadPercentage >= 0.0,
                    "Path overhead percentage should be non-negative, got: " + pathOverheadPercentage);
        }

        @Test
        @DisplayName("F10-T2-01: Unsolvable walled-off goal metrics consistency")
        void testF10_T2_01_UnsolvableWalledOffGoal_MetricsConsistency() {
            Maze walled = MazeTestFixtures.createWalledOffGoalMaze(11, 11);

            List<SearchResult> results = List.of(
                    bfs.solve(walled),
                    dfs.solve(walled),
                    astar.solve(walled)
            );

            for (SearchResult res : results) {
                assertFalse(res.pathFound(), res.algorithm() + " must report pathFound=false");
                assertTrue(res.path() == null || res.path().isEmpty(), "Path must be null or empty");
                assertEquals(0, res.getPathLength());
                assertTrue(res.exploredCount() > 0, "Accessible partition must be explored");
                SearchEvent lastEvent = res.events().get(res.events().size() - 1);
                assertEquals(EventType.NO_PATH_FOUND, lastEvent.type());
            }
        }

        @Test
        @DisplayName("F10-T2-02: Start equals goal immediate resolution metrics")
        void testF10_T2_02_StartEqualsGoal_ImmediateResolutionMetrics() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 42L);
            Position samePos = new Position(1, 1);

            List<SearchResult> results = List.of(
                    bfs.solve(maze, samePos, samePos),
                    dfs.solve(maze, samePos, samePos),
                    astar.solve(maze, samePos, samePos)
            );

            for (SearchResult res : results) {
                assertTrue(res.pathFound());
                assertEquals(1, res.path().size());
                assertEquals(samePos, res.path().get(0));
                assertEquals(0, res.getPathLength());
                assertEquals(1, res.exploredCount());
                assertTrue(res.durationNanos() >= 0);
                SearchEvent lastEvent = res.events().get(res.events().size() - 1);
                assertEquals(EventType.PATH_FOUND, lastEvent.type());
            }
        }

        @Test
        @DisplayName("F10-T2-03: Minimal 3x5 corridor metrics parity across all solvers")
        void testF10_T2_03_MinimalGrid_MetricsParity() {
            Maze corridor = MazeTestFixtures.createCorridorMaze(5);

            SearchResult rBfs = bfs.solve(corridor);
            SearchResult rDfs = dfs.solve(corridor);
            SearchResult rAstar = astar.solve(corridor);

            assertEquals(2, rBfs.getPathLength());
            assertEquals(2, rDfs.getPathLength());
            assertEquals(2, rAstar.getPathLength());

            assertEquals(rBfs.exploredCount(), rDfs.exploredCount());
            assertEquals(rBfs.exploredCount(), rAstar.exploredCount());
            assertEquals(rBfs.path(), rDfs.path());
            assertEquals(rBfs.path(), rAstar.path());
        }

        @Test
        @DisplayName("F10-T2-04: Concurrent multi-threaded solvers execution safety")
        void testF10_T2_04_ConcurrentSolversExecutionSafety() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(31, 31, 999L);

            assertDoesNotThrow(() -> {
                CompletableFuture<SearchResult> f1 = CompletableFuture.supplyAsync(() -> bfs.solve(maze));
                CompletableFuture<SearchResult> f2 = CompletableFuture.supplyAsync(() -> dfs.solve(maze));
                CompletableFuture<SearchResult> f3 = CompletableFuture.supplyAsync(() -> astar.solve(maze));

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

        @Test
        @DisplayName("F10-T2-05: Sub-millisecond duration formatting and precision sanity")
        void testF10_T2_05_DurationUnderflowAndPrecisionSanity() {
            Maze tiny = MazeTestFixtures.createCorridorMaze(3);
            for (int i = 0; i < 10; i++) {
                SearchResult res = astar.solve(tiny);
                assertTrue(res.durationNanos() > 0);
                assertTrue(res.getDurationMillis() >= 0.0);
                assertFalse(Double.isNaN(res.getDurationMillis()));
                assertFalse(Double.isInfinite(res.getDurationMillis()));
            }
        }
    }

    // =========================================================================
    // Nested Class 2: Tier 3 Cross-Feature Pairwise Combinatorial Tests (12 Tests)
    // Taguchi Orthogonal Array L9(3^4) + 3 Interaction Tests
    // =========================================================================
    @Nested
    @DisplayName("Tier 3: Pairwise Combinatorial Matrix Tests (Taguchi L9)")
    class Tier3PairwiseCombinatorialTests {

        private final RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
        private final BreadthFirstSearch bfs = new BreadthFirstSearch();
        private final DepthFirstSearch dfs = new DepthFirstSearch();
        private final AStarSearch astar = new AStarSearch();

        private Position findInteriorOpenCell(Maze maze) {
            int midR = (maze.getRows() / 2) | 1; // ensure odd
            int midC = (maze.getCols() / 2) | 1; // ensure odd
            Position center = new Position(midR, midC);
            if (maze.isInBounds(center) && maze.isOpen(center)) {
                return center;
            }
            return maze.getStart();
        }

        private SearchResult executePairwiseRun(int dim, long seed, MazeSolver solver, int orientationMode) {
            Maze maze = generator.generate(dim, dim, seed);
            assertEquals(dim, maze.getRows());
            assertEquals(dim, maze.getCols());

            Position start;
            Position goal;
            switch (orientationMode) {
                case 1 -> { // Standard: (1, 1) -> (dim - 2, dim - 2)
                    start = maze.getStart();
                    goal = maze.getGoal();
                }
                case 2 -> { // Inverted: (dim - 2, dim - 2) -> (1, 1)
                    start = maze.getGoal();
                    goal = maze.getStart();
                }
                case 3 -> { // Interior: Center -> (dim - 2, 1)
                    start = findInteriorOpenCell(maze);
                    goal = new Position(dim - 2, 1);
                }
                default -> throw new IllegalArgumentException("Unknown mode: " + orientationMode);
            }

            SearchResult result = solver.solve(maze, start, goal);

            // Universal Pairwise Invariants Assertions:
            assertTrue(result.pathFound(), "Solver " + solver.getAlgorithmType() + " must find path");
            assertValidContiguousPath(maze, result.path());
            assertEquals(start, result.path().get(0));
            assertEquals(goal, result.path().get(result.path().size() - 1));

            // Optimality contract
            if (solver instanceof BreadthFirstSearch || solver instanceof AStarSearch) {
                SearchResult bfsCheck = bfs.solve(maze, start, goal);
                assertEquals(bfsCheck.getPathLength(), result.getPathLength(),
                        "Optimal solver must match shortest path length");
            } else {
                SearchResult bfsCheck = bfs.solve(maze, start, goal);
                assertTrue(result.getPathLength() >= bfsCheck.getPathLength(),
                        "DFS length must be >= shortest path");
            }

            // Event monotonicity
            assertFalse(result.events().isEmpty());
            SearchEvent lastEvent = result.events().get(result.events().size() - 1);
            assertEquals(EventType.PATH_FOUND, lastEvent.type());
            assertEquals(result.path(), lastEvent.path());
            for (int k = 0; k < result.events().size(); k++) {
                assertEquals((long) k, result.events().get(k).stepIndex());
            }

            // Metrics sanity
            assertTrue(result.durationNanos() > 0);
            assertTrue(result.exploredCount() >= result.path().size());
            assertTrue(result.frontierCount() >= 0);

            return result;
        }

        @Test
        @DisplayName("P01: Small(15x15) | Seed 42 | BFS | Standard Corners")
        void testPairwise_P01_Small_Seed42_BFS_StandardCorners() {
            executePairwiseRun(15, 42L, bfs, 1);
        }

        @Test
        @DisplayName("P02: Small(15x15) | Seed 1337 | DFS | Inverted Corners")
        void testPairwise_P02_Small_Seed1337_DFS_InvertedCorners() {
            executePairwiseRun(15, 1337L, dfs, 2);
        }

        @Test
        @DisplayName("P03: Small(15x15) | Seed 9876543210 | A* | Interior Points")
        void testPairwise_P03_Small_SeedLarge_AStar_Interior() {
            executePairwiseRun(15, 9876543210L, astar, 3);
        }

        @Test
        @DisplayName("P04: Medium(31x31) | Seed 42 | DFS | Interior Points")
        void testPairwise_P04_Medium_Seed42_DFS_Interior() {
            executePairwiseRun(31, 42L, dfs, 3);
        }

        @Test
        @DisplayName("P05: Medium(31x31) | Seed 1337 | A* | Standard Corners")
        void testPairwise_P05_Medium_Seed1337_AStar_StandardCorners() {
            executePairwiseRun(31, 1337L, astar, 1);
        }

        @Test
        @DisplayName("P06: Medium(31x31) | Seed 9876543210 | BFS | Inverted Corners")
        void testPairwise_P06_Medium_SeedLarge_BFS_InvertedCorners() {
            executePairwiseRun(31, 9876543210L, bfs, 2);
        }

        @Test
        @DisplayName("P07: Large(51x51) | Seed 42 | A* | Inverted Corners")
        void testPairwise_P07_Large_Seed42_AStar_InvertedCorners() {
            executePairwiseRun(51, 42L, astar, 2);
        }

        @Test
        @DisplayName("P08: Large(51x51) | Seed 1337 | BFS | Interior Points")
        void testPairwise_P08_Large_Seed1337_BFS_Interior() {
            executePairwiseRun(51, 1337L, bfs, 3);
        }

        @Test
        @DisplayName("P09: Large(51x51) | Seed 9876543210 | DFS | Standard Corners")
        void testPairwise_P09_Large_SeedLarge_DFS_StandardCorners() {
            executePairwiseRun(51, 9876543210L, dfs, 1);
        }

        @Test
        @DisplayName("Cross-Feature: Sequential solvers state isolation")
        void testPairwise_CrossFeature_SequentialSolversStateIsolation() {
            Maze maze1 = generator.generate(31, 31, 1337L);
            SearchResult firstBfs = bfs.solve(maze1);
            dfs.solve(maze1);
            astar.solve(maze1);

            Maze maze2 = generator.generate(31, 31, 1337L);
            SearchResult secondBfs = bfs.solve(maze2);

            assertEquals(firstBfs.path(), secondBfs.path(),
                    "Re-running solver after others must yield bit-identical path");
            assertEquals(firstBfs.exploredCount(), secondBfs.exploredCount());
            assertEquals(firstBfs.events().size(), secondBfs.events().size());
        }

        @Test
        @DisplayName("Cross-Feature: Event stream to grid integrity across all pairwise runs")
        void testPairwise_CrossFeature_EventStreamToGridIntegrity() {
            int[][] configs = {
                    {15, 1}, {31, 2}, {51, 3}
            };
            long[] seeds = {42L, 1337L, 9876543210L};
            MazeSolver[] solvers = {bfs, dfs, astar};

            for (int i = 0; i < 3; i++) {
                int dim = configs[i][0];
                long seed = seeds[i];
                MazeSolver solver = solvers[i];
                Maze maze = generator.generate(dim, dim, seed);
                SearchResult result = solver.solve(maze);

                for (SearchEvent event : result.events()) {
                    if (event.position() != null) {
                        assertTrue(maze.isInBounds(event.position()),
                                "Event position " + event.position() + " must be in bounds");
                        assertTrue(maze.isOpen(event.position()),
                                "Event position " + event.position() + " must be OPEN");
                    }
                }
            }
        }

        @Test
        @DisplayName("Cross-Feature: Metric aggregation consistency")
        void testPairwise_CrossFeature_MetricAggregationConsistency() {
            List<SearchResult> allResults = new ArrayList<>();
            allResults.add(executePairwiseRun(15, 42L, bfs, 1));
            allResults.add(executePairwiseRun(15, 1337L, dfs, 2));
            allResults.add(executePairwiseRun(15, 9876543210L, astar, 3));
            allResults.add(executePairwiseRun(31, 42L, dfs, 3));
            allResults.add(executePairwiseRun(31, 1337L, astar, 1));
            allResults.add(executePairwiseRun(31, 9876543210L, bfs, 2));
            allResults.add(executePairwiseRun(51, 42L, astar, 2));
            allResults.add(executePairwiseRun(51, 1337L, bfs, 3));
            allResults.add(executePairwiseRun(51, 9876543210L, dfs, 1));

            assertEquals(9, allResults.size());
            long successfulRuns = allResults.stream().filter(SearchResult::pathFound).count();
            assertEquals(9, successfulRuns, "All 9 pairwise runs must find paths");

            double avgDuration = allResults.stream().mapToDouble(SearchResult::getDurationMillis).average().orElse(0.0);
            assertTrue(avgDuration > 0.0, "Average duration must be positive");

            int minPath = allResults.stream().mapToInt(SearchResult::getPathLength).min().orElse(0);
            assertTrue(minPath > 0, "Minimum path length across all runs must be > 0");
        }
    }

    // =========================================================================
    // Nested Class 3: Tier 4 Real-World Application Scenarios Tests (5 Tests)
    // =========================================================================
    @Nested
    @DisplayName("Tier 4: Real-World Application Scenarios (1-5)")
    class Tier4RealWorldScenariosTests {

        @Test
        @DisplayName("Scenario 1: Standard Exploration (31x31 BFS path & events)")
        void testScenario1_StandardExploration() {
            RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
            Maze maze = generator.generate(31, 31, 42L);

            BreadthFirstSearch bfs = new BreadthFirstSearch();
            SearchResult result = bfs.solve(maze);

            assertTrue(result.pathFound(), "BFS must find path in connected maze");
            assertNotNull(result.path(), "Returned path must not be null");
            assertEquals(new Position(1, 1), result.path().get(0));
            assertEquals(new Position(29, 29), result.path().get(result.path().size() - 1));

            // Verify strict step-by-step 4-directional path contiguity
            assertValidContiguousPath(maze, result.path());

            // Verify event stream structure
            List<SearchEvent> events = result.events();
            assertFalse(events.isEmpty());
            assertEquals(0L, events.get(0).stepIndex());
            SearchEvent lastEvent = events.get(events.size() - 1);
            assertEquals(EventType.PATH_FOUND, lastEvent.type());
            assertEquals(result.path(), lastEvent.path(), "Terminal event path must match result path");

            // Verify execution duration
            assertTrue(result.durationNanos() > 0, "Execution duration must be positive");
            assertTrue(result.getDurationMillis() < 1000.0, "Standard 31x31 BFS must solve in < 1s");
        }

        @Test
        @DisplayName("Scenario 2: Optimality Parity Comparison (41x41 BFS vs DFS vs A* on identical snapshot)")
        void testScenario2_OptimalityParityComparison() {
            RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
            Maze maze = generator.generate(41, 41, 1001L);

            CellType[][] originalGrid = maze.getGridCopy();

            BreadthFirstSearch bfs = new BreadthFirstSearch();
            DepthFirstSearch dfs = new DepthFirstSearch();
            AStarSearch astar = new AStarSearch();

            SearchResult bfsRes = bfs.solve(maze);
            SearchResult dfsRes = dfs.solve(maze);
            SearchResult astarRes = astar.solve(maze);

            // 1. Snapshot Immutability Invariant
            for (int r = 0; r < maze.getRows(); r++) {
                for (int c = 0; c < maze.getCols(); c++) {
                    assertEquals(originalGrid[r][c], maze.getCellType(r, c), "Maze snapshot must not be mutated");
                }
            }

            // 2. Optimality Parity Invariant
            assertEquals(bfsRes.getPathLength(), astarRes.getPathLength(),
                    "BFS and A* must return identical optimal shortest path length on unit-cost 4-direction grid");

            // 3. DFS Boundedness Invariant
            assertTrue(dfsRes.getPathLength() >= bfsRes.getPathLength(),
                    "DFS path length must be >= optimal path length");

            // 4. Heuristic Pruning Invariant
            assertTrue(astarRes.exploredCount() <= bfsRes.exploredCount(),
                    "A* with Manhattan heuristic must explore <= cells compared to unguided BFS");

            // 5. Valid Contiguous Paths for all 3
            assertValidContiguousPath(maze, bfsRes.path());
            assertValidContiguousPath(maze, dfsRes.path());
            assertValidContiguousPath(maze, astarRes.path());
        }

        @Test
        @DisplayName("Scenario 3: Stress & Scale (101x101 A* under 500ms budget, no stack overflow)")
        void testScenario3_StressAndScale() {
            assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
                RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
                Maze largeMaze = generator.generate(101, 101, 20261117L);

                assertEquals(101, largeMaze.getRows());
                assertEquals(101, largeMaze.getCols());
                assertEquals(new Position(1, 1), largeMaze.getStart());
                assertEquals(new Position(99, 99), largeMaze.getGoal());

                AStarSearch astar = new AStarSearch();
                SearchResult result = astar.solve(largeMaze);

                assertTrue(result.pathFound(), "A* must solve 101x101 maze");
                assertTrue(result.getDurationMillis() < 500.0,
                        "A* execution duration must be under 500ms budget, took: " + result.getDurationMillis() + "ms");
                assertTrue(result.exploredCount() <= 101 * 101);
                assertValidContiguousPath(largeMaze, result.path());
            });
        }

        enum SimCellState { UNVISITED, FRONTIER, EXPLORED, FINAL_PATH }

        @Test
        @DisplayName("Scenario 4: Offline Event Playback Simulation (21x21 event replay & deferred path reveal)")
        void testScenario4_OfflineEventPlaybackSimulation() {
            RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
            Maze maze = generator.generate(21, 21, 777L);

            BreadthFirstSearch bfs = new BreadthFirstSearch();
            SearchResult result = bfs.solve(maze);

            int rows = maze.getRows();
            int cols = maze.getCols();
            SimCellState[][] stateGrid = new SimCellState[rows][cols];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    stateGrid[r][c] = SimCellState.UNVISITED;
                }
            }

            List<SearchEvent> events = result.events();
            assertFalse(events.isEmpty());

            for (SearchEvent event : events) {
                if (event.type() == EventType.FRONTIER_ADDED) {
                    Position pos = event.position();
                    stateGrid[pos.row()][pos.col()] = SimCellState.FRONTIER;
                } else if (event.type() == EventType.CELL_EXPLORED) {
                    Position pos = event.position();
                    stateGrid[pos.row()][pos.col()] = SimCellState.EXPLORED;
                } else if (event.type() == EventType.PATH_FOUND) {
                    assertNotNull(event.path());
                    for (Position p : event.path()) {
                        stateGrid[p.row()][p.col()] = SimCellState.FINAL_PATH;
                    }
                }

                // Invariant: prior to PATH_FOUND, NO cell may be in FINAL_PATH state
                if (event.type() != EventType.PATH_FOUND) {
                    for (int r = 0; r < rows; r++) {
                        for (int c = 0; c < cols; c++) {
                            assertFalse(stateGrid[r][c] == SimCellState.FINAL_PATH,
                                    "Deferred path invariant violated: FINAL_PATH present before PATH_FOUND event");
                        }
                    }
                }
            }

            // Verify final path cells are correctly marked at completion
            for (Position p : result.path()) {
                assertEquals(SimCellState.FINAL_PATH, stateGrid[p.row()][p.col()]);
            }
        }

        @Test
        @DisplayName("Scenario 5: Seed Diversity & Determinism Audit (10 distinct seeds vs bit-identical determinism)")
        void testScenario5_SeedDiversityAndDeterminismAudit() {
            RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
            BreadthFirstSearch bfs = new BreadthFirstSearch();

            // Part A: Determinism Audit
            long[] detSeeds = {1L, 42L, 777L, 1337L, 999999L};
            for (long s : detSeeds) {
                Maze mazeA = generator.generate(25, 25, s);
                Maze mazeB = generator.generate(25, 25, s);

                for (int r = 0; r < 25; r++) {
                    for (int c = 0; c < 25; c++) {
                        assertEquals(mazeA.getCellType(r, c), mazeB.getCellType(r, c),
                                "Bit-exact determinism failed at (" + r + "," + c + ") for seed " + s);
                    }
                }
                assertEquals(mazeA.getStart(), mazeB.getStart());
                assertEquals(mazeA.getGoal(), mazeB.getGoal());

                SearchResult resA = bfs.solve(mazeA);
                SearchResult resB = bfs.solve(mazeB);
                assertEquals(resA.path(), resB.path());
                assertEquals(resA.exploredCount(), resB.exploredCount());
                assertEquals(resA.events().size(), resB.events().size());
            }

            // Part B: Diversity Audit across 10 distinct seeds
            long[] divSeeds = {101L, 102L, 103L, 104L, 105L, 106L, 107L, 108L, 109L, 110L};
            List<Maze> mazes = new ArrayList<>();
            for (long s : divSeeds) {
                mazes.add(generator.generate(25, 25, s));
            }

            int comparisons = 0;
            int duplicateCount = 0;
            for (int i = 0; i < mazes.size(); i++) {
                for (int j = i + 1; j < mazes.size(); j++) {
                    comparisons++;
                    Maze m1 = mazes.get(i);
                    Maze m2 = mazes.get(j);
                    int diffCount = 0;
                    for (int r = 0; r < 25; r++) {
                        for (int c = 0; c < 25; c++) {
                            if (m1.getCellType(r, c) != m2.getCellType(r, c)) {
                                diffCount++;
                            }
                        }
                    }
                    if (diffCount == 0) {
                        duplicateCount++;
                    }
                    assertTrue(diffCount > 0, "Seeds " + divSeeds[i] + " and " + divSeeds[j] + " must produce distinct layouts");
                }
            }

            assertEquals(45, comparisons, "10 choose 2 must equal 45 comparisons");
            assertEquals(0, duplicateCount, "0 duplicate layouts expected across 10 distinct seeds (100% uniqueness)");
        }
    }
}
