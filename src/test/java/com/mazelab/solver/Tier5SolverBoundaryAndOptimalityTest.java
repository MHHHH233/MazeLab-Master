package com.mazelab.solver;

import com.mazelab.event.EventType;
import com.mazelab.event.SearchEvent;
import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Tier 5 Adversarial Hardening: Solver Boundaries, Invariants & Concurrency Stress")
@Tag("tier5")
public class Tier5SolverBoundaryAndOptimalityTest {

    private RandomizedDfsGenerator generator;
    private BreadthFirstSearch bfs;
    private DepthFirstSearch dfs;
    private AStarSearch astar;

    @BeforeEach
    void setUp() {
        generator = new RandomizedDfsGenerator();
        bfs = new BreadthFirstSearch();
        dfs = new DepthFirstSearch();
        astar = new AStarSearch();
    }

    @Test
    @DisplayName("T5-07: Solvers handle Start equals Goal returning length 0 and single-node path")
    void testStartEqualsGoalBoundary() {
        Maze maze = generator.generate(21, 21, 111L);
        Position start = maze.getStart();

        for (MazeSolver solver : List.of(bfs, dfs, astar)) {
            SearchResult res = solver.solve(maze, start, start);

            assertTrue(res.pathFound(), solver.getAlgorithmType() + " must succeed when start == goal");
            assertEquals(0, res.getPathLength(), solver.getAlgorithmType() + " path length must be 0");
            assertEquals(List.of(start), res.path(), solver.getAlgorithmType() + " path must contain exactly start");
            assertEquals(1, res.exploredCount(), solver.getAlgorithmType() + " explored count must be 1");
            assertEquals(1, res.frontierCount(), solver.getAlgorithmType() + " frontier count must be 1");

            List<SearchEvent> events = res.events();
            assertFalse(events.isEmpty());
            assertEquals(EventType.PATH_FOUND, events.get(events.size() - 1).type());
        }
    }

    @Test
    @DisplayName("T5-08: Solvers handle Start adjacent to Goal with shortest path length 1")
    void testStartAdjacentToGoalBoundary() {
        Maze maze = generator.generate(21, 21, 222L);
        Position start = maze.getStart();
        List<Position> neighbors = maze.getPassableNeighbors(start);
        assertFalse(neighbors.isEmpty());
        Position adjacentGoal = neighbors.get(0);

        for (MazeSolver solver : List.of(bfs, astar)) {
            SearchResult res = solver.solve(maze, start, adjacentGoal);
            assertTrue(res.pathFound());
            assertEquals(1, res.getPathLength(), "Optimal path to adjacent cell must have length 1");
            assertEquals(List.of(start, adjacentGoal), res.path());
        }

        SearchResult dfsRes = dfs.solve(maze, start, adjacentGoal);
        assertTrue(dfsRes.pathFound());
        assertTrue(dfsRes.getPathLength() >= 1);
        assertEquals(start, dfsRes.path().get(0));
        assertEquals(adjacentGoal, dfsRes.path().get(dfsRes.path().size() - 1));
    }

    @Test
    @DisplayName("T5-09: Goal placed in isolated dead-end leaf node")
    void testGoalInIsolatedDeadEnd() {
        Maze maze = generator.generate(21, 21, 333L);

        // Find a dead-end cell (exactly 1 passable neighbor, not equal to start)
        Position deadEnd = null;
        for (int r = 1; r < maze.getRows() - 1; r++) {
            for (int c = 1; c < maze.getCols() - 1; c++) {
                Position p = new Position(r, c);
                if (maze.isOpen(p) && !p.equals(maze.getStart()) && maze.getPassableNeighbors(p).size() == 1) {
                    deadEnd = p;
                    break;
                }
            }
            if (deadEnd != null) break;
        }

        assertNotNull(deadEnd, "Maze should contain at least one dead end");

        for (MazeSolver solver : List.of(bfs, dfs, astar)) {
            SearchResult res = solver.solve(maze, maze.getStart(), deadEnd);
            assertTrue(res.pathFound(), solver.getAlgorithmType() + " failed to find goal in dead end");
            assertEquals(deadEnd, res.path().get(res.path().size() - 1));
        }
    }

    @Test
    @DisplayName("T5-10: Artificially partitioned maze with unreachable goal terminates with NO_PATH_FOUND")
    void testCompletelyWalledOffUnreachableGoal() {
        CellType[][] grid = new CellType[7][7];
        for (int r = 0; r < 7; r++) {
            Arrays.fill(grid[r], CellType.WALL);
        }
        // Room 1 (with start)
        grid[1][1] = CellType.OPEN;
        grid[1][2] = CellType.OPEN;
        // Room 2 (with goal, totally partitioned by walls)
        grid[5][5] = CellType.OPEN;
        grid[5][4] = CellType.OPEN;

        Maze walledMaze = new Maze(7, 7, grid, new Position(1, 1), new Position(5, 5));

        for (MazeSolver solver : List.of(bfs, dfs, astar)) {
            SearchResult res = solver.solve(walledMaze);
            assertFalse(res.pathFound(), solver.getAlgorithmType() + " must return pathFound=false for unreachable goal");
            assertTrue(res.path().isEmpty());
            assertEquals(0, res.getPathLength());

            List<SearchEvent> events = res.events();
            assertFalse(events.isEmpty());
            assertEquals(EventType.NO_PATH_FOUND, events.get(events.size() - 1).type());
        }
    }

    @Test
    @DisplayName("T5-11: Custom start on WALL terminates immediately with NO_PATH_FOUND")
    void testStartCellOnWallTerminatesGracefully() {
        Maze maze = generator.generate(15, 15, 444L);
        Position wallPos = new Position(0, 0); // perimeter wall

        for (MazeSolver solver : List.of(bfs, dfs, astar)) {
            SearchResult res = solver.solve(maze, wallPos, maze.getGoal());
            assertFalse(res.pathFound());
            assertTrue(res.path().isEmpty());
            assertFalse(res.events().isEmpty());
            assertEquals(EventType.NO_PATH_FOUND, res.events().get(0).type());
        }
    }

    @ParameterizedTest(name = "Aspect ratio {0}x{1}")
    @CsvSource({
            "5, 101",
            "101, 5",
            "15, 31",
            "31, 15",
            "51, 51",
            "25, 75"
    })
    @DisplayName("T5-12: Mathematical Optimality Parity L(BFS) == L(A*) <= L(DFS) across diverse aspect ratios")
    void testMathematicalOptimalityParityAcrossAspectRatios(int rows, int cols) {
        for (int i = 0; i < 10; i++) {
            long seed = (long) (rows * 1000 + cols * 100 + i * 7919 + 42);
            Maze maze = generator.generate(rows, cols, seed);

            SearchResult rBfs = bfs.solve(maze);
            SearchResult rAstar = astar.solve(maze);
            SearchResult rDfs = dfs.solve(maze);

            assertTrue(rBfs.pathFound());
            assertTrue(rAstar.pathFound());
            assertTrue(rDfs.pathFound());

            int lBfs = rBfs.getPathLength();
            int lAstar = rAstar.getPathLength();
            int lDfs = rDfs.getPathLength();

            // Axiom 1: L(BFS) == L(A*) strictly
            assertEquals(lBfs, lAstar, "BFS and A* path length mismatch on " + rows + "x" + cols + " seed " + seed);

            // Axiom 2: L(BFS) <= L(DFS) strictly
            assertTrue(lBfs <= lDfs, "DFS cannot be strictly shorter than optimal BFS on " + rows + "x" + cols);

            // Path integrity verification
            assertContinuousAcyclicPath(maze, rBfs.path(), maze.getStart(), maze.getGoal(), "BFS");
            assertContinuousAcyclicPath(maze, rAstar.path(), maze.getStart(), maze.getGoal(), "A*");
            assertContinuousAcyclicPath(maze, rDfs.path(), maze.getStart(), maze.getGoal(), "DFS");
        }
    }

    @Test
    @DisplayName("T5-13: Concurrency Stress: 30 simultaneous threads solving identical Maze snapshot")
    void testHighConcurrencySolvingOnSharedMaze() throws Exception {
        Maze sharedMaze = generator.generate(51, 51, 5555L);
        int threadCount = 30;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicBoolean errorDetected = new AtomicBoolean(false);

        SearchResult baselineBfs = bfs.solve(sharedMaze);
        SearchResult baselineDfs = dfs.solve(sharedMaze);
        SearchResult baselineAstar = astar.solve(sharedMaze);

        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threadCount; i++) {
            final int id = i;
            futures.add(pool.submit(() -> {
                try {
                    latch.await();
                    MazeSolver solver;
                    SearchResult ref;
                    switch (id % 3) {
                        case 0 -> { solver = bfs; ref = baselineBfs; }
                        case 1 -> { solver = dfs; ref = baselineDfs; }
                        default -> { solver = astar; ref = baselineAstar; }
                    }

                    SearchResult result = solver.solve(sharedMaze);
                    assertEquals(ref.getPathLength(), result.getPathLength());
                    assertEquals(ref.exploredCount(), result.exploredCount());
                    assertEquals(ref.path(), result.path());
                    successCount.incrementAndGet();
                } catch (Throwable t) {
                    errorDetected.set(true);
                }
            }));
        }

        latch.countDown();
        for (Future<?> f : futures) {
            f.get(10, TimeUnit.SECONDS);
        }
        pool.shutdown();
        assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));

        assertFalse(errorDetected.get());
        assertEquals(threadCount, successCount.get());
    }

    @Test
    @DisplayName("T5-14: SearchResult and SearchEvent collections and records immutability contracts")
    void testResultAndEventImmutabilityContracts() {
        Maze maze = generator.generate(15, 15, 666L);
        SearchResult result = bfs.solve(maze);

        assertThrows(UnsupportedOperationException.class, () -> result.path().add(new Position(0, 0)));
        assertThrows(UnsupportedOperationException.class, () -> result.events().add(SearchEvent.noPathFound(0)));

        assertThrows(IllegalArgumentException.class, () ->
                new SearchEvent(-1, EventType.FRONTIER_ADDED, new Position(1, 1), null));
        assertThrows(NullPointerException.class, () ->
                new SearchEvent(0, null, new Position(1, 1), null));
    }

    private void assertContinuousAcyclicPath(Maze maze, List<Position> path, Position start, Position goal, String algo) {
        assertNotNull(path, algo + ": Path is null");
        assertFalse(path.isEmpty(), algo + ": Path is empty");
        assertEquals(start, path.get(0), algo + ": Path does not start at start");
        assertEquals(goal, path.get(path.size() - 1), algo + ": Path does not terminate at goal");

        Set<Position> visited = new HashSet<>();
        for (int i = 0; i < path.size(); i++) {
            Position pos = path.get(i);
            assertTrue(maze.isInBounds(pos), algo + ": Cell out of bounds: " + pos);
            assertTrue(maze.isOpen(pos), algo + ": Cell is a wall: " + pos);
            assertTrue(visited.add(pos), algo + ": Duplicate node in path: " + pos);

            if (i > 0) {
                Position prev = path.get(i - 1);
                assertEquals(1, prev.manhattanDistanceTo(pos),
                        algo + ": Discontinuous step between " + prev + " and " + pos);
            }
        }
    }
}
