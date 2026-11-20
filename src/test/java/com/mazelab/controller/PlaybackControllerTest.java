package com.mazelab.controller;

import com.mazelab.JavaFxTestSupport;
import com.mazelab.event.SearchEvent;
import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.SearchResult;
import com.mazelab.view.MazeCanvas;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("PlaybackController Lifecycle, Replay & Invariants")
class PlaybackControllerTest {

    @BeforeAll
    static void initJavaFx() {
        JavaFxTestSupport.ensurePlatformInitialized();
    }

    private MazeCanvas canvas;
    private PlaybackController controller;
    private Maze maze;

    @BeforeEach
    void setUp() {
        canvas = new MazeCanvas(400, 400);
        maze = new RandomizedDfsGenerator().generate(15, 15, 42L);
        canvas.renderMaze(maze);
        controller = new PlaybackController(canvas);
    }

    @Nested
    @DisplayName("State Transitions (IDLE, PLAYING, PAUSED, COMPLETED)")
    class StateTransitionTests {

        @Test
        @DisplayName("Initial state is IDLE with 0 steps")
        void initialStateIsIdle() {
            assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());
            assertEquals(0, controller.getCurrentStep());
            assertEquals(0, controller.getTotalSteps());
        }

        @Test
        @DisplayName("Calling play with empty events remains IDLE")
        void playWithEmptyEventsRemainsIdle() {
            controller.setEvents(List.of());
            controller.play();
            assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());
        }

        @Test
        @DisplayName("Calling play transitions to PLAYING and pause transitions to PAUSED")
        void playAndPauseTransitions() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2)),
                    SearchEvent.cellExplored(1, new Position(1, 2))
            );
            controller.setEvents(events);
            assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());

            controller.play();
            assertEquals(PlaybackController.PlaybackState.PLAYING, controller.getState());

            controller.pause();
            assertEquals(PlaybackController.PlaybackState.PAUSED, controller.getState());

            controller.play();
            assertEquals(PlaybackController.PlaybackState.PLAYING, controller.getState());
            controller.pause();
        }

        @Test
        @DisplayName("Stepping from IDLE transitions to PAUSED")
        void stepFromIdleTransitionsToPaused() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2)),
                    SearchEvent.cellExplored(1, new Position(1, 2))
            );
            controller.setEvents(events);

            controller.step();
            assertEquals(PlaybackController.PlaybackState.PAUSED, controller.getState());
            assertEquals(1, controller.getCurrentStep());
        }

        @Test
        @DisplayName("Stepping when PLAYING pauses playback and advances one step")
        void stepWhenPlayingPauses() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2)),
                    SearchEvent.cellExplored(1, new Position(1, 2))
            );
            controller.setEvents(events);

            controller.play();
            controller.step();
            assertEquals(PlaybackController.PlaybackState.PAUSED, controller.getState());
            assertEquals(1, controller.getCurrentStep());
        }

        @Test
        @DisplayName("Reaching final event transitions to COMPLETED")
        void steppingToEndTransitionsToCompleted() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2))
            );
            controller.setEvents(events);

            controller.step();
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());
            assertEquals(1, controller.getCurrentStep());
        }

        @Test
        @DisplayName("Calling play when COMPLETED rewinds to step 0 and transitions to PLAYING")
        void playWhenCompletedRewinds() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2))
            );
            controller.setEvents(events);
            controller.step();
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());

            controller.play();
            assertEquals(PlaybackController.PlaybackState.PLAYING, controller.getState());
            controller.pause();
        }

        @Test
        @DisplayName("Reset transitions from any state back to IDLE")
        void resetTransitionsToIdle() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2)),
                    SearchEvent.cellExplored(1, new Position(1, 2))
            );
            controller.setEvents(events);
            controller.step();
            assertEquals(PlaybackController.PlaybackState.PAUSED, controller.getState());

            controller.reset();
            assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());
            assertEquals(0, controller.getCurrentStep());
        }
    }

    @Nested
    @DisplayName("Stepping and Batch Controls")
    class StepAndBatchTests {

        @Test
        @DisplayName("step advances event counter by exactly 1")
        void stepAdvancesByOne() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2)),
                    SearchEvent.cellExplored(1, new Position(1, 2)),
                    SearchEvent.frontierAdded(2, new Position(1, 3))
            );
            controller.setEvents(events);

            controller.step();
            assertEquals(1, controller.getCurrentStep());
            controller.step();
            assertEquals(2, controller.getCurrentStep());
            controller.step();
            assertEquals(3, controller.getCurrentStep());
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());

            // Further steps do not exceed total steps
            controller.step();
            assertEquals(3, controller.getCurrentStep());
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());
        }

        @Test
        @DisplayName("playBatch advances by specified count")
        void playBatchAdvancesByCount() {
            List<SearchEvent> events = new ArrayList<>();
            for (int i = 0; i < 10; i++) {
                events.add(SearchEvent.frontierAdded(i, new Position(1, i + 1)));
            }
            controller.setEvents(events);

            controller.playBatch(4);
            assertEquals(4, controller.getCurrentStep());

            controller.playBatch(4);
            assertEquals(8, controller.getCurrentStep());

            controller.playBatch(5); // exceeds remaining 2
            assertEquals(10, controller.getCurrentStep());
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());
        }

        @Test
        @DisplayName("playToEnd advances directly to end of sequence")
        void playToEndReachesCompleted() {
            List<SearchEvent> events = new ArrayList<>();
            for (int i = 0; i < 25; i++) {
                events.add(SearchEvent.frontierAdded(i, new Position(1, i % 10 + 1)));
            }
            controller.setEvents(events);

            controller.playToEnd();
            assertEquals(25, controller.getCurrentStep());
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());
        }
    }

    @Nested
    @DisplayName("Dynamic Speed Regulation")
    class SpeedRegulationTests {

        @Test
        @DisplayName("Default speed is 20.0")
        void defaultSpeed() {
            assertEquals(20.0, controller.getSpeed(), 0.001);
        }

        @Test
        @DisplayName("Speed cannot be set to zero or negative")
        void speedClampedToPositive() {
            controller.setSpeed(-10.0);
            assertTrue(controller.getSpeed() > 0.0);

            controller.setSpeed(0.0);
            assertTrue(controller.getSpeed() > 0.0);
        }

        @Test
        @DisplayName("getStepsPerSecond scales monotonically with speed")
        void speedScalingMonotonic() {
            controller.setSpeed(1.0);
            double rate1 = controller.getStepsPerSecond();

            controller.setSpeed(10.0);
            double rate10 = controller.getStepsPerSecond();

            controller.setSpeed(50.0);
            double rate50 = controller.getStepsPerSecond();

            controller.setSpeed(100.0);
            double rate100 = controller.getStepsPerSecond();

            assertTrue(rate1 < rate10, "Rate at 10x must exceed 1x");
            assertTrue(rate10 < rate50, "Rate at 50x must exceed 10x");
            assertTrue(rate50 < rate100, "Rate at 100x must exceed 50x");
        }
    }

    @Nested
    @DisplayName("Deferred Path Reveal Invariant")
    class DeferredPathRevealTests {

        @Test
        @DisplayName("Canvas final path is strictly suppressed until PATH_FOUND event is reached")
        void deferredFinalPathReveal() {
            SearchResult result = new BreadthFirstSearch().solve(maze);
            assertTrue(result.pathFound(), "Maze must be solvable");
            assertNotNull(result.path());
            assertFalse(result.path().isEmpty());

            controller.setEvents(result.events());

            int total = controller.getTotalSteps();
            assertTrue(total > 0);

            // Find index of the PATH_FOUND event
            int pathFoundIndex = -1;
            for (int i = 0; i < result.events().size(); i++) {
                if (result.events().get(i).type() == com.mazelab.event.EventType.PATH_FOUND) {
                    pathFoundIndex = i;
                    break;
                }
            }
            assertTrue(pathFoundIndex >= 0, "Must have a PATH_FOUND event");

            // Step through all exploration events prior to PATH_FOUND
            for (int i = 0; i < pathFoundIndex; i++) {
                controller.step();
                assertTrue(canvas.getFinalPath().isEmpty(),
                        "Final path must remain strictly empty during exploration step " + i);
            }

            // Step the PATH_FOUND event
            controller.step();
            assertEquals(pathFoundIndex + 1, controller.getCurrentStep());

            // Path must now be rendered on canvas
            assertFalse(canvas.getFinalPath().isEmpty(), "Final path must now be rendered upon PATH_FOUND");
            assertEquals(result.path(), canvas.getFinalPath());
        }

        @Test
        @DisplayName("Resetting controller clears canvas overlays and path")
        void resetClearsCanvas() {
            SearchResult result = new AStarSearch().solve(maze);
            controller.setEvents(result.events());
            controller.playToEnd();

            assertFalse(canvas.getFinalPath().isEmpty());

            controller.reset();
            assertTrue(canvas.getFinalPath().isEmpty(), "Reset must clear canvas final path");
            assertTrue(canvas.getFrontierCells().isEmpty(), "Reset must clear canvas frontier");
            assertTrue(canvas.getExploredCells().isEmpty(), "Reset must clear canvas explored");
            assertEquals(0, controller.getCurrentStep());
            assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());
        }
    }

    @Nested
    @DisplayName("Observer Callbacks")
    class CallbackTests {

        @Test
        @DisplayName("onStateChanged callback fires on state transitions")
        void onStateChangedFires() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2)),
                    SearchEvent.cellExplored(1, new Position(1, 2))
            );
            controller.setEvents(events);

            AtomicBoolean stateChanged = new AtomicBoolean(false);
            controller.setOnStateChanged(() -> stateChanged.set(true));

            controller.step();
            assertTrue(stateChanged.get());

            stateChanged.set(false);
            controller.reset();
            assertTrue(stateChanged.get());
        }

        @Test
        @DisplayName("onStepChanged callback fires with updated step index")
        void onStepChangedFiresWithIndex() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2)),
                    SearchEvent.cellExplored(1, new Position(1, 2)),
                    SearchEvent.frontierAdded(2, new Position(1, 3))
            );
            controller.setEvents(events);

            AtomicInteger observedStep = new AtomicInteger(-1);
            controller.setOnStepChanged(observedStep::set);

            controller.step();
            assertEquals(1, observedStep.get());

            controller.step();
            assertEquals(2, observedStep.get());
        }

        @Test
        @DisplayName("onCompleted callback fires when sequence finishes")
        void onCompletedFires() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2))
            );
            controller.setEvents(events);

            AtomicBoolean completed = new AtomicBoolean(false);
            controller.setOnCompleted(() -> completed.set(true));

            controller.step();
            assertTrue(completed.get());
        }
    }

    @Nested
    @DisplayName("State Invalidation")
    class InvalidationTests {

        @Test
        @DisplayName("Setting new events invalidates previous playback and resets to IDLE")
        void setEventsInvalidatesPreviousState() {
            List<SearchEvent> events1 = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 2)),
                    SearchEvent.cellExplored(1, new Position(1, 2))
            );
            controller.setEvents(events1);
            controller.step();
            assertEquals(1, controller.getCurrentStep());
            assertEquals(PlaybackController.PlaybackState.PAUSED, controller.getState());

            List<SearchEvent> events2 = List.of(
                    SearchEvent.frontierAdded(0, new Position(2, 2))
            );
            controller.setEvents(events2);

            assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());
            assertEquals(0, controller.getCurrentStep());
            assertEquals(1, controller.getTotalSteps());
            assertTrue(canvas.getFrontierCells().isEmpty());
            assertTrue(canvas.getExploredCells().isEmpty());
        }
    }
}
