package com.mazelab.event;

import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.MazeTestFixtures;
import com.mazelab.solver.SearchResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Feature F9: Event-Driven Playback Sequencing & Deferred Path Reveal Test Suite")
class SearchEventSequenceTest {

    public enum CellVisualState {
        UNVISITED,
        FRONTIER,
        EXPLORED,
        FINAL_PATH
    }

    /**
     * Headless state machine simulating the playback controller logic (Play, Step Forward, Reset, Speed batching).
     */
    public static class HeadlessPlaybackEngine {
        private final List<SearchEvent> events;
        private int currentStep = 0;
        private final Map<Position, CellVisualState> cellStates = new HashMap<>();
        private boolean pathRevealed = false;
        private List<Position> revealedPath = null;

        public HeadlessPlaybackEngine(List<SearchEvent> events) {
            this.events = (events != null) ? List.copyOf(events) : List.of();
        }

        public void stepForward() {
            if (isFinished()) {
                return;
            }
            SearchEvent event = events.get(currentStep++);
            applyEvent(event);
        }

        public void stepForward(int batchCount) {
            for (int i = 0; i < batchCount && !isFinished(); i++) {
                stepForward();
            }
        }

        private void applyEvent(SearchEvent event) {
            switch (event.type()) {
                case FRONTIER_ADDED -> {
                    if (event.position() != null) {
                        cellStates.put(event.position(), CellVisualState.FRONTIER);
                    }
                }
                case CELL_EXPLORED -> {
                    if (event.position() != null) {
                        cellStates.put(event.position(), CellVisualState.EXPLORED);
                    }
                }
                case PATH_FOUND -> {
                    pathRevealed = true;
                    revealedPath = event.path();
                    if (revealedPath != null) {
                        for (Position pos : revealedPath) {
                            cellStates.put(pos, CellVisualState.FINAL_PATH);
                        }
                    }
                }
                case NO_PATH_FOUND -> pathRevealed = false;
            }
        }

        public void reset() {
            currentStep = 0;
            cellStates.clear();
            pathRevealed = false;
            revealedPath = null;
        }

        public boolean isFinished() {
            return currentStep >= events.size();
        }

        public int getCurrentStep() {
            return currentStep;
        }

        public boolean isPathRevealed() {
            return pathRevealed;
        }

        public List<Position> getRevealedPath() {
            return revealedPath;
        }

        public CellVisualState getCellState(Position pos) {
            return cellStates.getOrDefault(pos, CellVisualState.UNVISITED);
        }

        public Map<Position, CellVisualState> getCellStatesCopy() {
            return Map.copyOf(cellStates);
        }

        public Set<Position> getExploredPositions() {
            return cellStates.entrySet().stream()
                    .filter(e -> e.getValue() == CellVisualState.EXPLORED || e.getValue() == CellVisualState.FINAL_PATH)
                    .map(Map.Entry::getKey)
                    .collect(Collectors.toSet());
        }
    }

    @Nested
    @DisplayName("Tier 1: Feature Coverage Tests")
    class Tier1FeatureTests {

        @Test
        @DisplayName("F9-T1-01: Deferred final path suppression throughout exploration")
        void testDeferredFinalPathSuppressionDuringExploration() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 42L);
            SearchResult result = new BreadthFirstSearch().solve(maze);
            List<SearchEvent> events = result.events();

            HeadlessPlaybackEngine playback = new HeadlessPlaybackEngine(events);
            int totalEvents = events.size();
            assertTrue(totalEvents > 2);

            // Step through all exploration events up to just before PATH_FOUND
            for (int k = 0; k < totalEvents - 1; k++) {
                playback.stepForward();
                assertFalse(playback.isPathRevealed(),
                        "Path must remain strictly suppressed at step " + k + " before terminal event");
                assertNull(playback.getRevealedPath(),
                        "Revealed path must remain null before terminal event");
            }

            // Step into the terminal PATH_FOUND event
            playback.stepForward();
            assertTrue(playback.isPathRevealed(), "Path must reveal immediately upon PATH_FOUND event");
            assertEquals(result.path(), playback.getRevealedPath(),
                    "Revealed path must match solver reconstructed path");
            assertTrue(playback.isFinished(), "Playback should now be finished");
        }

        @Test
        @DisplayName("F9-T1-02: Playback step forward applies individual event state transitions")
        void testPlaybackStepForwardAppliesIndividualEventState() {
            Position pos = new Position(1, 2);
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, pos),
                    SearchEvent.cellExplored(1, pos)
            );

            HeadlessPlaybackEngine playback = new HeadlessPlaybackEngine(events);
            assertEquals(CellVisualState.UNVISITED, playback.getCellState(pos));

            // Step 1: FRONTIER_ADDED
            playback.stepForward();
            assertEquals(CellVisualState.FRONTIER, playback.getCellState(pos),
                    "Position must transition to FRONTIER");

            // Step 2: CELL_EXPLORED
            playback.stepForward();
            assertEquals(CellVisualState.EXPLORED, playback.getCellState(pos),
                    "Position must transition to EXPLORED");
            assertTrue(playback.isFinished());
        }

        @Test
        @DisplayName("F9-T1-03: Playback reset clears all exploration and path state")
        void testPlaybackResetClearsAllExplorationAndPathState() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(11, 11, 777L);
            SearchResult result = new BreadthFirstSearch().solve(maze);

            HeadlessPlaybackEngine playback = new HeadlessPlaybackEngine(result.events());
            // Fast-forward to end
            while (!playback.isFinished()) {
                playback.stepForward();
            }

            assertTrue(playback.isFinished());
            assertTrue(playback.isPathRevealed());
            assertFalse(playback.getExploredPositions().isEmpty());

            // Reset
            playback.reset();

            assertEquals(0, playback.getCurrentStep(), "Step must reset to 0");
            assertFalse(playback.isFinished(), "Playback should no longer be finished");
            assertFalse(playback.isPathRevealed(), "Path reveal must reset to false");
            assertNull(playback.getRevealedPath(), "Revealed path must be cleared to null");
            assertTrue(playback.getExploredPositions().isEmpty(), "Explored positions set must be empty after reset");
        }

        @Test
        @DisplayName("F9-T1-04: Playback replay is deterministic and repeatable")
        void testPlaybackReplayIsDeterministicAndRepeatable() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(11, 11, 888L);
            SearchResult result = new BreadthFirstSearch().solve(maze);

            HeadlessPlaybackEngine playback = new HeadlessPlaybackEngine(result.events());

            // Run 1
            while (!playback.isFinished()) {
                playback.stepForward();
            }
            Map<Position, CellVisualState> run1States = playback.getCellStatesCopy();

            // Reset and Run 2
            playback.reset();
            while (!playback.isFinished()) {
                playback.stepForward();
            }
            Map<Position, CellVisualState> run2States = playback.getCellStatesCopy();

            assertEquals(run1States, run2States,
                    "Replaying the event sequence after reset must produce bit-identical cell visual states");
        }

        @Test
        @DisplayName("F9-T1-05: Playback speed batching does not drop events")
        void testPlaybackSpeedBatchingDoesNotDropEvents() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 123L);
            SearchResult result = new BreadthFirstSearch().solve(maze);
            List<SearchEvent> events = result.events();

            HeadlessPlaybackEngine batchEngine = new HeadlessPlaybackEngine(events);
            HeadlessPlaybackEngine stepEngine = new HeadlessPlaybackEngine(events);

            // StepEngine advances 1 by 1
            while (!stepEngine.isFinished()) {
                stepEngine.stepForward();
            }

            // BatchEngine advances in batches of 7 events (simulating speed slider ticks)
            while (!batchEngine.isFinished()) {
                batchEngine.stepForward(7);
            }

            assertEquals(events.size(), batchEngine.getCurrentStep());
            assertEquals(stepEngine.getCellStatesCopy(), batchEngine.getCellStatesCopy(),
                    "Batch-stepped playback must reach identical visual state as single-step playback");
            assertEquals(stepEngine.isPathRevealed(), batchEngine.isPathRevealed());
        }
    }

    @Nested
    @DisplayName("Tier 2: Boundary & Corner Cases")
    class Tier2BoundaryTests {

        @Test
        @DisplayName("F9-T2-01: Empty or single event sequence handling")
        void testPlaybackEmptyOrSingleEventSequence() {
            // Empty sequence
            HeadlessPlaybackEngine emptyPlayback = new HeadlessPlaybackEngine(List.of());
            assertTrue(emptyPlayback.isFinished());
            assertDoesNotThrow(() -> emptyPlayback.stepForward(), "Stepping on empty sequence must be a safe no-op");
            assertEquals(0, emptyPlayback.getCurrentStep());

            // Single event sequence
            List<SearchEvent> single = List.of(SearchEvent.noPathFound(0));
            HeadlessPlaybackEngine singlePlayback = new HeadlessPlaybackEngine(single);
            assertFalse(singlePlayback.isFinished());
            singlePlayback.stepForward();
            assertTrue(singlePlayback.isFinished());
            assertEquals(1, singlePlayback.getCurrentStep());
            assertFalse(singlePlayback.isPathRevealed());
        }

        @Test
        @DisplayName("F9-T2-02: Stepping beyond end is a safe no-op")
        void testPlaybackBoundaryStepBeyondEndIsSafeNoOp() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 1)),
                    SearchEvent.cellExplored(1, new Position(1, 1)),
                    SearchEvent.pathFound(2, new Position(1, 1), List.of(new Position(1, 1)))
            );

            HeadlessPlaybackEngine playback = new HeadlessPlaybackEngine(events);
            // Step 20 times on a 3-event sequence
            for (int i = 0; i < 20; i++) {
                assertDoesNotThrow(() -> playback.stepForward());
            }

            assertEquals(3, playback.getCurrentStep(), "Step counter must clamp at events size");
            assertTrue(playback.isFinished());
            assertTrue(playback.isPathRevealed());
        }

        @Test
        @DisplayName("F9-T2-03: Playback reset from intermediate paused state")
        void testPlaybackResetFromIntermediatePausedState() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(15, 15, 42L);
            SearchResult result = new BreadthFirstSearch().solve(maze);

            HeadlessPlaybackEngine playback = new HeadlessPlaybackEngine(result.events());
            // Advance halfway
            playback.stepForward(25);
            assertEquals(25, playback.getCurrentStep());
            assertFalse(playback.getExploredPositions().isEmpty());

            // Reset from paused state
            playback.reset();
            assertEquals(0, playback.getCurrentStep());
            assertTrue(playback.getExploredPositions().isEmpty());
            assertFalse(playback.isPathRevealed());
        }

        @Test
        @DisplayName("F9-T2-04: Playback on unreachable goal NO_PATH_FOUND event")
        void testPlaybackOnUnreachableGoalNoPathEvent() {
            Maze walled = MazeTestFixtures.createWalledOffGoalMaze(7, 7);
            SearchResult result = new BreadthFirstSearch().solve(walled);

            HeadlessPlaybackEngine playback = new HeadlessPlaybackEngine(result.events());
            while (!playback.isFinished()) {
                playback.stepForward();
                assertFalse(playback.isPathRevealed(), "Path must never be revealed on unsolvable maze");
            }

            assertTrue(playback.isFinished());
            assertFalse(playback.isPathRevealed(), "Path must remain false after NO_PATH_FOUND");
            assertNull(playback.getRevealedPath());
        }

        @Test
        @DisplayName("F9-T2-05: Playback state model independence across instances")
        void testPlaybackStateModelThreadSafetyAndIndependence() {
            Maze maze = MazeTestFixtures.createGeneratedMaze(11, 11, 999L);
            SearchResult result = new BreadthFirstSearch().solve(maze);
            List<SearchEvent> sharedEvents = result.events();

            HeadlessPlaybackEngine engineA = new HeadlessPlaybackEngine(sharedEvents);
            HeadlessPlaybackEngine engineB = new HeadlessPlaybackEngine(sharedEvents);

            engineA.stepForward(15);
            assertEquals(15, engineA.getCurrentStep());
            assertEquals(0, engineB.getCurrentStep(), "Advancing engine A must not affect engine B");

            engineB.stepForward(5);
            assertEquals(15, engineA.getCurrentStep());
            assertEquals(5, engineB.getCurrentStep());
        }
    }
}
