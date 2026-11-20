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

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Feature F4: Breadth-First Search (BFS) Solver Test Suite")
class BreadthFirstSearchTest {

    private BreadthFirstSearch bfs;

    @BeforeEach
    void setUp() {
        bfs = new BreadthFirstSearch();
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
        @DisplayName("F4-T1-01: BFS finds optimal path in simple corridor")
        void testBfsFindsOptimalPathInSimpleCorridor() {
            Maze corridor = MazeTestFixtures.createCorridorMaze(7);
            SearchResult result = bfs.solve(corridor);

            assertTrue(result.pathFound(), "BFS must find path in open corridor");
            assertEquals(AlgorithmType.BFS, result.algorithm(), "Algorithm must be BFS");
            assertEquals(4, result.getPathLength(), "3x7 corridor path length must be exactly 4 steps");
            List<Position> expected = List.of(
                    new Position(1, 1),
                    new Position(1, 2),
                    new Position(1, 3),
                    new Position(1, 4),
                    new Position(1, 5)
            );
            assertEquals(expected, result.path(), "BFS path must traverse the corridor linearly");
            assertValidContiguousPath(corridor, result.path());
        }

        @Test
        @DisplayName("F4-T1-02: BFS selects shortest branch over long detour")
        void testBfsSelectsShortestBranchOverLongDetour() {
            Maze branching = MazeTestFixtures.createBranchingMaze();
            SearchResult result = bfs.solve(branching);

            assertTrue(result.pathFound(), "BFS must find path in branching maze");
            assertEquals(8, result.getPathLength(), "BFS must choose 8-step optimal route over detour");
            assertValidContiguousPath(branching, result.path());
            // Verify path follows the 8-step direct route down column 1 and across row 5
            assertTrue(result.path().contains(new Position(2, 1)), "Optimal path should go down column 1");
            assertTrue(result.path().contains(new Position(5, 1)), "Optimal path should reach (5, 1)");
            assertFalse(result.path().contains(new Position(1, 4)), "Optimal path should not explore detour");
        }

        @Test
        @DisplayName("F4-T1-03: BFS solves generated random maze with optimal path")
        void testBfsSolvesGeneratedRandomMazeOptimalPath() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 42L);
            SearchResult result = bfs.solve(maze);

            assertTrue(result.pathFound(), "BFS must find path in connected generated maze");
            assertEquals(maze.getStart(), result.path().get(0), "Path must start at maze start");
            assertEquals(maze.getGoal(), result.path().get(result.path().size() - 1), "Path must end at maze goal");
            assertValidContiguousPath(maze, result.path());
            assertTrue(result.getPathLength() >= maze.getStart().manhattanDistanceTo(maze.getGoal()),
                    "Path length must be at least Manhattan distance");
        }

        @Test
        @DisplayName("F4-T1-04: Explored and frontier counts consistency")
        void testBfsMetricsExploredAndFrontierCountsConsistency() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(11, 11, 777L);
            SearchResult result = bfs.solve(maze);

            long exploredEventCount = result.events().stream()
                    .filter(e -> e.type() == EventType.CELL_EXPLORED)
                    .count();
            long frontierEventCount = result.events().stream()
                    .filter(e -> e.type() == EventType.FRONTIER_ADDED)
                    .count();

            assertEquals(exploredEventCount, result.exploredCount(),
                    "Explored count must match CELL_EXPLORED event count");
            assertEquals(frontierEventCount, result.frontierCount(),
                    "Frontier count must match FRONTIER_ADDED event count");
            assertTrue(result.frontierCount() >= result.exploredCount(),
                    "Frontier count must be >= explored count in BFS");
            assertTrue(result.exploredCount() >= result.getPathLength() + 1,
                    "Explored count must be at least path node count");
        }

        @Test
        @DisplayName("F4-T1-05: BFS navigates custom start and goal parameters")
        void testBfsCustomStartAndGoalParameters() {
            Maze room = MazeTestFixtures.createOpenRoomMaze(9);
            Position customStart = new Position(3, 3);
            Position customGoal = new Position(5, 7);

            SearchResult result = bfs.solve(room, customStart, customGoal);

            assertTrue(result.pathFound(), "BFS must find path between custom positions");
            assertEquals(customStart, result.path().get(0), "Path must start at custom start");
            assertEquals(customGoal, result.path().get(result.path().size() - 1), "Path must end at custom goal");
            int expectedOptimal = customStart.manhattanDistanceTo(customGoal);
            assertEquals(expectedOptimal, result.getPathLength(), "Path length in open room must equal Manhattan distance");
            assertValidContiguousPath(room, result.path());
        }
    }

    @Nested
    @DisplayName("Tier 2: Boundary & Corner Cases")
    class Tier2BoundaryTests {

        @Test
        @DisplayName("F4-T2-01: Start equals goal produces immediate 0-length path")
        void testBfsStartEqualsGoal() {
            Maze maze = MazeTestFixtures.createOpenRoomMaze(5);
            Position samePos = new Position(1, 1);

            SearchResult result = bfs.solve(maze, samePos, samePos);

            assertTrue(result.pathFound(), "Start equals goal must report pathFound=true");
            assertEquals(0, result.getPathLength(), "Path length must be 0");
            assertEquals(1, result.path().size(), "Path must contain exactly 1 position");
            assertEquals(samePos, result.path().get(0), "Path element must be start position");
            assertEquals(1, result.exploredCount(), "Only start cell should be explored");
            assertNotNull(result.events());
            SearchEvent lastEvent = result.events().get(result.events().size() - 1);
            assertEquals(EventType.PATH_FOUND, lastEvent.type(), "Last event must be PATH_FOUND");
        }

        @Test
        @DisplayName("F4-T2-02: Unreachable walled-off goal returns no path")
        void testBfsUnreachableWalledOffGoalReturnsNoPath() {
            Maze walledMaze = MazeTestFixtures.createWalledOffGoalMaze(7, 7);
            SearchResult result = bfs.solve(walledMaze);

            assertFalse(result.pathFound(), "Unreachable goal must report pathFound=false");
            assertEquals(0, result.getPathLength(), "Path length must be 0 when no path exists");
            assertTrue(result.path() == null || result.path().isEmpty(), "Path must be empty or null");
            assertFalse(result.events().isEmpty(), "Events must not be empty");
            SearchEvent lastEvent = result.events().get(result.events().size() - 1);
            assertEquals(EventType.NO_PATH_FOUND, lastEvent.type(), "Last event must be NO_PATH_FOUND");
        }

        @Test
        @DisplayName("F4-T2-03: Start cell surrounded by walls terminates with no path")
        void testBfsStartSurroundedByWalls() {
            int rows = 5;
            int cols = 5;
            CellType[][] grid = new CellType[rows][cols];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    grid[r][c] = CellType.WALL;
                }
            }
            grid[1][1] = CellType.OPEN; // isolated start
            grid[3][3] = CellType.OPEN; // goal
            Maze isolatedMaze = new Maze(rows, cols, grid, new Position(1, 1), new Position(3, 3));

            SearchResult result = bfs.solve(isolatedMaze);

            assertFalse(result.pathFound(), "Isolated start cannot reach goal");
            assertEquals(1, result.exploredCount(), "Only the start cell should be explored");
            assertEquals(1, result.frontierCount(), "Only start cell was added to frontier");
            SearchEvent lastEvent = result.events().get(result.events().size() - 1);
            assertEquals(EventType.NO_PATH_FOUND, lastEvent.type(), "Must emit NO_PATH_FOUND");
        }

        @Test
        @DisplayName("F4-T2-04: Deterministic tie-breaking in open room across repeated runs")
        void testBfsDeterministicTieBreakingInOpenRoom() {
            Maze openRoom = MazeTestFixtures.createOpenRoomMaze(5);

            SearchResult run1 = bfs.solve(openRoom);
            SearchResult run2 = bfs.solve(openRoom);

            assertEquals(run1.path(), run2.path(), "Consecutive runs must produce identical paths");
            assertEquals(run1.exploredCount(), run2.exploredCount(), "Explored counts must be identical");
            assertEquals(run1.frontierCount(), run2.frontierCount(), "Frontier counts must be identical");
            assertEquals(run1.events().size(), run2.events().size(), "Event sequences must have identical sizes");
            for (int i = 0; i < run1.events().size(); i++) {
                assertEquals(run1.events().get(i).type(), run2.events().get(i).type());
                assertEquals(run1.events().get(i).position(), run2.events().get(i).position());
                assertEquals(run1.events().get(i).stepIndex(), run2.events().get(i).stepIndex());
            }
        }

        @Test
        @DisplayName("F4-T2-05: Null input validation")
        void testBfsNullInputValidation() {
            Maze maze = MazeTestFixtures.createOpenRoomMaze(5);
            Position validPos = new Position(1, 1);

            assertThrows(RuntimeException.class, () -> bfs.solve(null), "Null maze must throw exception");
            assertThrows(RuntimeException.class, () -> bfs.solve(null, validPos, validPos),
                    "Null maze with positions must throw exception");
            assertThrows(RuntimeException.class, () -> bfs.solve(maze, null, validPos),
                    "Null start position must throw exception");
            assertThrows(RuntimeException.class, () -> bfs.solve(maze, validPos, null),
                    "Null goal position must throw exception");
        }
    }
}
