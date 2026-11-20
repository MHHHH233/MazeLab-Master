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

@DisplayName("Feature F6: A* Search Pathfinding Solver Test Suite")
class AStarSearchTest {

    private AStarSearch astar;
    private BreadthFirstSearch bfs;

    @BeforeEach
    void setUp() {
        astar = new AStarSearch();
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
        @DisplayName("F6-T1-01: A* finds shortest path in corridor")
        void testAStarFindsShortestPathInCorridor() {
            Maze corridor = MazeTestFixtures.createCorridorMaze(9); // 3x9 corridor, (1,1) to (1,7)
            SearchResult result = astar.solve(corridor);

            assertTrue(result.pathFound(), "A* must solve open corridor");
            assertEquals(AlgorithmType.ASTAR, result.algorithm(), "Algorithm must be ASTAR");
            assertEquals(6, result.getPathLength(), "3x9 corridor from (1,1) to (1,7) has length 6");
            assertValidContiguousPath(corridor, result.path());
        }

        @Test
        @DisplayName("F6-T1-02: Manhattan heuristic directs search toward goal with reduced exploration")
        void testAStarManhattanHeuristicDirectsSearchTowardGoal() {
            Maze room = MazeTestFixtures.createOpenRoomMaze(15); // 15x15 open room, 169 interior open cells
            SearchResult astarResult = astar.solve(room);
            SearchResult bfsResult = bfs.solve(room);

            assertTrue(astarResult.pathFound(), "A* must find path in open room");
            assertEquals(24, astarResult.getPathLength(), "15x15 open room path length is 24 steps");
            assertEquals(bfsResult.getPathLength(), astarResult.getPathLength(),
                    "A* must find optimal path matching BFS");
            // A* heuristic guides search diagonally towards goal, exploring far fewer cells than BFS radial expansion
            assertTrue(astarResult.exploredCount() < 60,
                    "A* should explore < 60 cells in 15x15 open room, got: " + astarResult.exploredCount());
            assertTrue(astarResult.exploredCount() < bfsResult.exploredCount(),
                    "A* must explore fewer cells than unguided BFS in open grid");
        }

        @Test
        @DisplayName("F6-T1-03: A* finds optimal path around wall obstacle")
        void testAStarOptimalPathAroundWallObstacle() {
            // 7x7 maze with a barrier wall in the center
            int rows = 7;
            int cols = 7;
            CellType[][] grid = new CellType[rows][cols];
            for (int r = 0; r < rows; r++) {
                for (int c = 0; c < cols; c++) {
                    grid[r][c] = CellType.OPEN;
                }
            }
            // Perimeter walls
            for (int r = 0; r < rows; r++) {
                grid[r][0] = CellType.WALL;
                grid[r][cols - 1] = CellType.WALL;
            }
            for (int c = 0; c < cols; c++) {
                grid[0][c] = CellType.WALL;
                grid[rows - 1][c] = CellType.WALL;
            }
            // Center obstacle barrier blocking direct diagonal line: (2,2) to (4,2)
            grid[2][2] = CellType.WALL;
            grid[3][2] = CellType.WALL;
            grid[4][2] = CellType.WALL;
            grid[2][3] = CellType.WALL;
            grid[3][3] = CellType.WALL;
            grid[4][3] = CellType.WALL;

            Maze obstacleMaze = new Maze(rows, cols, grid, new Position(1, 1), new Position(5, 5));
            SearchResult result = astar.solve(obstacleMaze);
            SearchResult bfsResult = bfs.solve(obstacleMaze);

            assertTrue(result.pathFound(), "A* must route around obstacle");
            assertEquals(bfsResult.getPathLength(), result.getPathLength(),
                    "A* must find strictly optimal route around obstacle matching BFS");
            assertValidContiguousPath(obstacleMaze, result.path());
        }

        @Test
        @DisplayName("F6-T1-04: G-score monotonic increment per step")
        void testAStarGScoreMonotonicIncrementPerStep() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(21, 21, 2026L);
            SearchResult result = astar.solve(maze);

            assertTrue(result.pathFound(), "A* must solve generated maze");
            assertValidContiguousPath(maze, result.path());
            assertEquals(result.path().size() - 1, result.getPathLength(),
                    "Path length must equal path node count minus 1");
        }

        @Test
        @DisplayName("F6-T1-05: SearchResult metrics and events are complete")
        void testAStarSearchResultMetricsAndEventsComplete() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(11, 11, 42L);
            SearchResult result = astar.solve(maze);

            assertTrue(result.pathFound(), "Path must be found");
            assertTrue(result.frontierCount() > 0, "Frontier count must be positive");
            assertTrue(result.exploredCount() > 0, "Explored count must be positive");
            assertTrue(result.durationNanos() > 0, "Duration must be positive");
            assertNotNull(result.events(), "Events list must not be null");
            assertFalse(result.events().isEmpty(), "Events must not be empty");
            SearchEvent lastEvent = result.events().get(result.events().size() - 1);
            assertEquals(EventType.PATH_FOUND, lastEvent.type(), "Last event must be PATH_FOUND");
            assertEquals(result.path(), lastEvent.path(), "Last event path must match result path");
        }
    }

    @Nested
    @DisplayName("Tier 2: Boundary & Corner Cases")
    class Tier2BoundaryTests {

        @Test
        @DisplayName("F6-T2-01: Start equals goal terminates immediately with length 0")
        void testAStarStartEqualsGoal() {
            Maze maze = MazeTestFixtures.createOpenRoomMaze(5);
            Position samePos = new Position(1, 1);

            SearchResult result = astar.solve(maze, samePos, samePos);

            assertTrue(result.pathFound(), "Start equals goal must report success");
            assertEquals(0, result.getPathLength(), "Path length must be 0");
            assertEquals(List.of(samePos), result.path(), "Path contains only start cell");
            assertEquals(1, result.exploredCount(), "Explored count should be 1");
        }

        @Test
        @DisplayName("F6-T2-02: Unreachable walled goal returns NO_PATH_FOUND")
        void testAStarUnreachableWalledGoalNoPath() {
            Maze walledMaze = MazeTestFixtures.createWalledOffGoalMaze(7, 7);
            SearchResult result = astar.solve(walledMaze);

            assertFalse(result.pathFound(), "Walled off goal must return false");
            assertEquals(0, result.getPathLength(), "Path length must be 0");
            assertTrue(result.path() == null || result.path().isEmpty(), "Path must be empty or null");
            SearchEvent lastEvent = result.events().get(result.events().size() - 1);
            assertEquals(EventType.NO_PATH_FOUND, lastEvent.type(), "Last event must be NO_PATH_FOUND");
        }

        @Test
        @DisplayName("F6-T2-03: Stale queue entries handling and shortcut discovery")
        void testAStarStaleQueueEntriesHandling() {
            // Maze where an intermediate node can be reached first with higher cost, then updated with lower cost
            Maze branching = MazeTestFixtures.createBranchingMaze();
            SearchResult result = astar.solve(branching);

            assertTrue(result.pathFound(), "A* must solve branching maze");
            assertEquals(8, result.getPathLength(), "A* must find 8-step optimal route despite detour");
            assertValidContiguousPath(branching, result.path());
        }

        @Test
        @DisplayName("F6-T2-04: Cul-de-sac detour resolution backtracks away from goal")
        void testAStarCulDeSacDetourResolution() {
            Maze culDeSac = MazeTestFixtures.createCulDeSacMaze();
            SearchResult result = astar.solve(culDeSac);

            assertTrue(result.pathFound(), "A* must route out of cul-de-sac");
            assertValidContiguousPath(culDeSac, result.path());
            SearchResult bfsResult = bfs.solve(culDeSac);
            assertEquals(bfsResult.getPathLength(), result.getPathLength(),
                    "A* path length must match BFS optimal length in cul-de-sac");
        }

        @Test
        @DisplayName("F6-T2-05: Deterministic tie-breaking on equal f-scores")
        void testAStarDeterministicTieBreakingEqualF() {
            Maze room = MazeTestFixtures.createOpenRoomMaze(7);

            SearchResult run1 = astar.solve(room);
            SearchResult run2 = astar.solve(room);

            assertEquals(run1.path(), run2.path(), "Paths must be identical across repeated runs");
            assertEquals(run1.exploredCount(), run2.exploredCount(), "Explored counts must match");
            assertEquals(run1.events().size(), run2.events().size(), "Event counts must match");
            for (int i = 0; i < run1.events().size(); i++) {
                assertEquals(run1.events().get(i).type(), run2.events().get(i).type());
                assertEquals(run1.events().get(i).position(), run2.events().get(i).position());
            }
        }
    }
}
