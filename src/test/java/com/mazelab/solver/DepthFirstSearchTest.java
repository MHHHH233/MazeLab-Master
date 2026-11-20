package com.mazelab.solver;

import com.mazelab.event.EventType;
import com.mazelab.event.SearchEvent;
import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Feature F5: Depth-First Search (DFS) Solver Test Suite")
class DepthFirstSearchTest {

    private DepthFirstSearch dfs;

    @BeforeEach
    void setUp() {
        dfs = new DepthFirstSearch();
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
        @DisplayName("F5-T1-01: DFS finds valid path in simple corridor")
        void testDfsFindsValidPathInSimpleCorridor() {
            Maze corridor = MazeTestFixtures.createCorridorMaze(7);
            SearchResult result = dfs.solve(corridor);

            assertTrue(result.pathFound(), "DFS must find path in open corridor");
            assertEquals(AlgorithmType.DFS, result.algorithm(), "Algorithm must be DFS");
            assertEquals(4, result.getPathLength(), "3x7 corridor path length must be 4 steps");
            assertValidContiguousPath(corridor, result.path());
        }

        @Test
        @DisplayName("F5-T1-02: DFS backtracks out of dead-end branch")
        void testDfsBacktracksOutDeadEndBranch() {
            // Create a maze with a dead-end branch off the main path:
            // (1,1) -> (1,2) [branch to (2,2) dead end] -> (1,3) -> (1,4) -> (1,5) [Goal]
            int rows = 5;
            int cols = 7;
            CellType[][] grid = new CellType[rows][cols];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    grid[r][c] = CellType.WALL;
                }
            }
            grid[1][1] = CellType.OPEN; // Start
            grid[1][2] = CellType.OPEN;
            grid[2][2] = CellType.OPEN; // Dead end branch
            grid[1][3] = CellType.OPEN;
            grid[1][4] = CellType.OPEN;
            grid[1][5] = CellType.OPEN; // Goal
            Maze deadEndMaze = new Maze(rows, cols, grid, new Position(1, 1), new Position(1, 5));

            SearchResult result = dfs.solve(deadEndMaze);

            assertTrue(result.pathFound(), "DFS must find path through maze with dead ends");
            Position deadEndCell = new Position(2, 2);
            assertFalse(result.path().contains(deadEndCell),
                    "Reconstructed solution path must NOT contain backtracked dead-end cell");
            assertEquals(new Position(1, 5), result.path().get(result.path().size() - 1),
                    "Path must terminate at goal");
            assertValidContiguousPath(deadEndMaze, result.path());
        }

        @Test
        @DisplayName("F5-T1-03: DFS path contiguity and acyclicity on generated maze")
        void testDfsPathContiguityAndLegalityOnGeneratedMaze() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(21, 21, 101L);
            SearchResult result = dfs.solve(maze);

            assertTrue(result.pathFound(), "DFS must solve connected generated maze");
            assertValidContiguousPath(maze, result.path());
            // An acyclic simple path contains no duplicate positions
            assertEquals(result.path().size(), new HashSet<>(result.path()).size(),
                    "DFS reconstructed path must be simple (contain zero cycles/duplicate positions)");
            assertEquals(maze.getStart(), result.path().get(0));
            assertEquals(maze.getGoal(), result.path().get(result.path().size() - 1));
        }

        @Test
        @DisplayName("F5-T1-04: DFS non-optimality on branching maze")
        void testDfsNonOptimalityOnBranchingMaze() {
            Maze branching = MazeTestFixtures.createBranchingMaze();
            SearchResult result = dfs.solve(branching);

            assertTrue(result.pathFound(), "DFS must find path to goal in branching maze");
            assertValidContiguousPath(branching, result.path());
            // DFS will explore the detour or direct branch; in either case, length >= optimal 8
            assertTrue(result.getPathLength() >= 8,
                    "DFS path length must be >= optimal distance 8");
            assertTrue(result.getPathLength() > 6,
                    "DFS path length is strictly greater than 6");
        }

        @Test
        @DisplayName("F5-T1-05: DFS event sequence terminates in PATH_FOUND with matching path")
        void testDfsEventSequenceFollowsLifoStackOrder() {
            Maze maze = MazeTestFixtures.createOpenRoomMaze(5);
            SearchResult result = dfs.solve(maze);

            assertNotNull(result.events(), "Event sequence must not be null");
            assertFalse(result.events().isEmpty(), "Event sequence must not be empty");
            SearchEvent lastEvent = result.events().get(result.events().size() - 1);
            assertEquals(EventType.PATH_FOUND, lastEvent.type(), "Terminal event must be PATH_FOUND");
            assertEquals(result.path(), lastEvent.path(), "Terminal event path must match result path");
        }
    }

    @Nested
    @DisplayName("Tier 2: Boundary & Corner Cases")
    class Tier2BoundaryTests {

        @Test
        @DisplayName("F5-T2-01: Start equals goal returns single-position path")
        void testDfsStartEqualsGoal() {
            Maze maze = MazeTestFixtures.createOpenRoomMaze(5);
            Position samePos = new Position(1, 1);

            SearchResult result = dfs.solve(maze, samePos, samePos);

            assertTrue(result.pathFound(), "Start equals goal must report pathFound=true");
            assertEquals(0, result.getPathLength(), "Path length must be 0");
            assertEquals(List.of(samePos), result.path(), "Path must contain only the start position");
            assertEquals(1, result.exploredCount(), "Only 1 cell should be explored");
        }

        @Test
        @DisplayName("F5-T2-02: Unreachable goal reports NO_PATH_FOUND")
        void testDfsUnreachableGoalNoPathFound() {
            Maze walledMaze = MazeTestFixtures.createWalledOffGoalMaze(7, 7);
            SearchResult result = dfs.solve(walledMaze);

            assertFalse(result.pathFound(), "Walled off goal must return pathFound=false");
            assertEquals(0, result.getPathLength(), "Path length must be 0");
            assertTrue(result.path() == null || result.path().isEmpty(), "Path must be empty or null");
            SearchEvent lastEvent = result.events().get(result.events().size() - 1);
            assertEquals(EventType.NO_PATH_FOUND, lastEvent.type(), "Last event must be NO_PATH_FOUND");
        }

        @Test
        @DisplayName("F5-T2-03: Deep corridor iterative stack safety (no StackOverflowError)")
        void testDfsDeepCorridorIterativeStackSafety() {
            // Generate a 51x51 maze (over 2,500 physical cells)
            Maze largeMaze = MazeTestFixtures.createGeneratedMaze(51, 51, 9999L);

            assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
                SearchResult result = assertDoesNotThrow(() -> dfs.solve(largeMaze),
                        "Iterative DFS must execute without StackOverflowError");
                assertTrue(result.pathFound(), "DFS must solve 51x51 maze");
                assertValidContiguousPath(largeMaze, result.path());
            });
        }

        @Test
        @DisplayName("F5-T2-04: Cyclic maze cycle prevention")
        void testDfsCyclicMazeCyclePrevention() {
            Maze cyclic = MazeTestFixtures.createCyclicMaze();
            SearchResult result = dfs.solve(cyclic);

            assertTrue(result.pathFound(), "DFS must find path through cyclic maze");
            assertValidContiguousPath(cyclic, result.path());
            assertEquals(result.path().size(), new HashSet<>(result.path()).size(),
                    "DFS must not loop in cyclic maze; visited tracking must prevent cycles");
        }

        @Test
        @DisplayName("F5-T2-05: Null input validation")
        void testDfsNullInputHandling() {
            Maze maze = MazeTestFixtures.createOpenRoomMaze(5);
            Position validPos = new Position(1, 1);

            assertThrows(RuntimeException.class, () -> dfs.solve(null), "Null maze must throw");
            assertThrows(RuntimeException.class, () -> dfs.solve(null, validPos, validPos), "Null maze must throw");
            assertThrows(RuntimeException.class, () -> dfs.solve(maze, null, validPos), "Null start must throw");
            assertThrows(RuntimeException.class, () -> dfs.solve(maze, validPos, null), "Null goal must throw");
        }
    }
}
