package com.mazelab.solver;

import com.mazelab.event.EventType;
import com.mazelab.event.SearchEvent;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Feature F8: Monotonic Duration Profiling & Event Tracing Test Suite")
class MonotonicProfilingTest {

    private BreadthFirstSearch bfs;
    private DepthFirstSearch dfs;
    private AStarSearch astar;

    @BeforeEach
    void setUp() {
        bfs = new BreadthFirstSearch();
        dfs = new DepthFirstSearch();
        astar = new AStarSearch();
    }

    @Nested
    @DisplayName("Tier 1: Feature Coverage Tests")
    class Tier1FeatureTests {

        @Test
        @DisplayName("F8-T1-01: Monotonic duration is strictly non-negative and correctly converts to millis")
        void testMonotonicDurationNonNegativeAndAccurateConversion() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 42L);

            MazeSolver[] solvers = {bfs, dfs, astar};
            for (MazeSolver solver : solvers) {
                SearchResult result = solver.solve(maze);
                assertTrue(result.durationNanos() > 0,
                        solver.getAlgorithmType() + " durationNanos must be strictly positive");
                double expectedMillis = result.durationNanos() / 1_000_000.0;
                assertEquals(expectedMillis, result.getDurationMillis(), 1e-9,
                        solver.getAlgorithmType() + " getDurationMillis must equal durationNanos / 1e6");
                assertTrue(result.getDurationMillis() < 1000.0,
                        "15x15 solve duration must be reasonable (< 1000ms)");
            }
        }

        @Test
        @DisplayName("F8-T1-02: Event stepIndex is strictly monotonic (0, 1, 2, ..., N-1)")
        void testEventStepIndexStrictlyMonotonic() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 101L);
            SearchResult result = bfs.solve(maze);

            List<SearchEvent> events = result.events();
            assertFalse(events.isEmpty(), "Events must not be empty");
            for (int i = 0; i < events.size(); i++) {
                assertEquals((long) i, events.get(i).stepIndex(),
                        "Event stepIndex at index " + i + " must equal " + i);
            }
        }

        @Test
        @DisplayName("F8-T1-03: FRONTIER_ADDED strictly precedes CELL_EXPLORED for every expanded cell")
        void testFrontierAddedPrecedesCellExplored() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(11, 11, 555L);
            MazeSolver[] solvers = {bfs, astar};

            for (MazeSolver solver : solvers) {
                SearchResult result = solver.solve(maze);
                Map<Position, Long> frontierSteps = new HashMap<>();
                Map<Position, Long> exploredSteps = new HashMap<>();

                for (SearchEvent event : result.events()) {
                    if (event.type() == EventType.FRONTIER_ADDED) {
                        frontierSteps.putIfAbsent(event.position(), event.stepIndex());
                    } else if (event.type() == EventType.CELL_EXPLORED) {
                        exploredSteps.putIfAbsent(event.position(), event.stepIndex());
                    }
                }

                // Verify for all explored cells that frontier added occurred before cell explored
                for (Map.Entry<Position, Long> entry : exploredSteps.entrySet()) {
                    Position pos = entry.getKey();
                    long exploredStep = entry.getValue();
                    assertTrue(frontierSteps.containsKey(pos),
                            "Explored position " + pos + " must have been added to frontier first (" + solver.getAlgorithmType() + ")");
                    long frontierStep = frontierSteps.get(pos);
                    assertTrue(frontierStep < exploredStep,
                            "Frontier step " + frontierStep + " must precede explored step " + exploredStep + " at " + pos);
                }
            }
        }

        @Test
        @DisplayName("F8-T1-04: Terminal event is PATH_FOUND for solvable and NO_PATH_FOUND for unsolvable")
        void testTerminalEventIsPathFoundOrNoPath() {
            Maze solvable = MazeTestFixtures.createGeneratedMaze(11, 11, 42L);
            Maze unsolvable = MazeTestFixtures.createWalledOffGoalMaze(7, 7);

            SearchResult solvableResult = bfs.solve(solvable);
            SearchResult unsolvableResult = bfs.solve(unsolvable);

            SearchEvent lastSolvable = solvableResult.events().get(solvableResult.events().size() - 1);
            assertEquals(EventType.PATH_FOUND, lastSolvable.type(), "Solvable terminal event must be PATH_FOUND");
            assertNotNull(lastSolvable.path(), "PATH_FOUND event must contain the path");
            assertEquals(solvableResult.path(), lastSolvable.path());

            SearchEvent lastUnsolvable = unsolvableResult.events().get(unsolvableResult.events().size() - 1);
            assertEquals(EventType.NO_PATH_FOUND, lastUnsolvable.type(), "Unsolvable terminal event must be NO_PATH_FOUND");
            assertNull(lastUnsolvable.path(), "NO_PATH_FOUND event path must be null");
        }

        @Test
        @DisplayName("F8-T1-05: Exploration events do not leak final path (path is null before PATH_FOUND)")
        void testExplorationEventsDoNotLeakFinalPath() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 999L);
            SearchResult result = bfs.solve(maze);

            List<SearchEvent> events = result.events();
            assertTrue(events.size() > 1, "Must have multiple events");

            for (int i = 0; i < events.size() - 1; i++) {
                SearchEvent event = events.get(i);
                assertTrue(event.type() == EventType.FRONTIER_ADDED || event.type() == EventType.CELL_EXPLORED,
                        "Pre-terminal events must be exploration events");
                assertNull(event.path(), "Exploration event at step " + event.stepIndex() + " must have null path");
            }
        }
    }

    @Nested
    @DisplayName("Tier 2: Boundary & Corner Cases")
    class Tier2BoundaryTests {

        @Test
        @DisplayName("F8-T2-01: Duration clock isolation from downstream animation/delays")
        void testDurationClockIsolationUnderSimulatedDelay() throws InterruptedException {
            Maze maze = MazeTestFixtures.createGeneratedMaze(11, 11, 42L);
            SearchResult result = bfs.solve(maze);

            // Simulate UI or playback delay
            Thread.sleep(30);

            // The recorded durationNanos must NOT include the 30ms sleep
            assertTrue(result.getDurationMillis() < 25.0,
                    "Recorded duration should measure pure solver loop (< 25ms), got: " + result.getDurationMillis() + "ms");
        }

        @Test
        @DisplayName("F8-T2-02: Event sequence on immediate start equals goal")
        void testEventSequenceOnImmediateStartEqualsGoal() {
            Maze maze = MazeTestFixtures.createOpenRoomMaze(5);
            Position samePos = new Position(1, 1);

            SearchResult result = bfs.solve(maze, samePos, samePos);

            List<SearchEvent> events = result.events();
            assertFalse(events.isEmpty());
            SearchEvent lastEvent = events.get(events.size() - 1);
            assertEquals(EventType.PATH_FOUND, lastEvent.type());
            assertEquals(List.of(samePos), lastEvent.path());
        }

        @Test
        @DisplayName("F8-T2-03: Event sequence on unreachable goal terminates strictly with NO_PATH_FOUND")
        void testEventSequenceOnUnreachableGoal() {
            Maze walled = MazeTestFixtures.createWalledOffGoalMaze(7, 7);
            SearchResult result = astar.solve(walled);

            List<SearchEvent> events = result.events();
            assertFalse(events.isEmpty());
            SearchEvent lastEvent = events.get(events.size() - 1);
            assertEquals(EventType.NO_PATH_FOUND, lastEvent.type());
            assertNull(lastEvent.path());
        }

        @Test
        @DisplayName("F8-T2-04: Event list immutability via defensive copying")
        void testEventListImmutabilityDefensiveCopy() {
            Maze maze = MazeTestFixtures.createOpenRoomMaze(5);
            SearchResult result = bfs.solve(maze);

            List<SearchEvent> events = result.events();
            assertThrows(UnsupportedOperationException.class, events::clear,
                    "SearchResult events list must be unmodifiable");
            assertThrows(UnsupportedOperationException.class, () -> events.add(SearchEvent.noPathFound(999)),
                    "SearchResult events list must be unmodifiable");
        }

        @Test
        @DisplayName("F8-T2-05: Event sequence under direct adjacent move")
        void testEventSequenceUnderDirectAdjacentMove() {
            // 3x5 corridor: (1,1) is start, (1,2) is goal
            Maze corridor = MazeTestFixtures.createCorridorMaze(5);
            Position start = new Position(1, 1);
            Position goal = new Position(1, 2);

            SearchResult result = bfs.solve(corridor, start, goal);

            assertTrue(result.pathFound());
            assertEquals(1, result.getPathLength());
            assertEquals(List.of(start, goal), result.path());

            List<SearchEvent> events = result.events();
            assertEquals(EventType.FRONTIER_ADDED, events.get(0).type());
            assertEquals(start, events.get(0).position());

            assertEquals(EventType.CELL_EXPLORED, events.get(1).type());
            assertEquals(start, events.get(1).position());

            SearchEvent last = events.get(events.size() - 1);
            assertEquals(EventType.PATH_FOUND, last.type());
            assertEquals(goal, last.position());
            assertEquals(List.of(start, goal), last.path());
        }
    }
}
