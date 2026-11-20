package com.mazelab.controller;

import com.mazelab.JavaFxTestSupport;
import com.mazelab.event.SearchEvent;
import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.SearchResult;
import com.mazelab.view.MazeCanvas;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Tier 5 Adversarial: PlaybackController State Machine & Speed Extremes")
public class PlaybackAdversarialTest {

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
    @DisplayName("Empty, Single & Large Sequence Boundaries")
    class SequenceBoundaryTests {

        @Test
        @DisplayName("Rapid interleaved operations on empty event list stay in IDLE without throwing exceptions")
        void rapidOperationsOnEmptyEventList() {
            controller.setEvents(Collections.emptyList());

            assertDoesNotThrow(() -> {
                controller.play();
                assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());

                controller.step();
                assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());

                controller.playBatch(10);
                assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());

                controller.playToEnd();
                assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());

                controller.pause();
                assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());

                controller.reset();
                assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());
            });

            assertEquals(0, controller.getCurrentStep());
            assertEquals(0, controller.getTotalSteps());
        }

        @Test
        @DisplayName("Single-event sequence transitions to COMPLETED on first step and rewinds cleanly")
        void singleEventSequenceLifecycle() {
            List<SearchEvent> single = List.of(SearchEvent.frontierAdded(0, new Position(1, 1)));
            controller.setEvents(single);

            assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());
            controller.step();
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());
            assertEquals(1, controller.getCurrentStep());

            // Extra steps remain clamped at total steps
            controller.step();
            assertEquals(1, controller.getCurrentStep());
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());

            // play() from COMPLETED rewinds and transitions to PLAYING
            controller.play();
            assertEquals(PlaybackController.PlaybackState.PLAYING, controller.getState());
            controller.pause();
        }

        @Test
        @DisplayName("Stress test 50,000 events with batch stepping, playToEnd, and reset")
        void stress50kEventSequence() {
            List<SearchEvent> largeEvents = new ArrayList<>(50_000);
            for (int i = 0; i < 49_999; i++) {
                largeEvents.add(SearchEvent.cellExplored(i, new Position(i % 100, (i / 100) % 100)));
            }
            largeEvents.add(SearchEvent.pathFound(49_999, List.of(new Position(0, 0), new Position(1, 1))));

            controller.setEvents(largeEvents);
            assertEquals(50_000, controller.getTotalSteps());
            assertEquals(0, controller.getCurrentStep());

            controller.playBatch(15_000);
            assertEquals(15_000, controller.getCurrentStep());

            controller.playBatch(20_000);
            assertEquals(35_000, controller.getCurrentStep());

            controller.playToEnd();
            assertEquals(50_000, controller.getCurrentStep());
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());

            controller.reset();
            assertEquals(0, controller.getCurrentStep());
            assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());
            assertTrue(canvas.getFinalPath().isEmpty());
        }

        @Test
        @DisplayName("Rapid randomized fuzzing of 1,000 operations preserves state invariant")
        void rapidRandomizedFuzzing() {
            List<SearchEvent> events = new ArrayList<>(2_000);
            for (int i = 0; i < 2_000; i++) {
                events.add(SearchEvent.cellExplored(i, new Position(i % 30, i / 30)));
            }
            controller.setEvents(events);

            Random rng = new Random(1337);
            assertDoesNotThrow(() -> {
                for (int k = 0; k < 1_000; k++) {
                    int op = rng.nextInt(6);
                    switch (op) {
                        case 0 -> controller.play();
                        case 1 -> controller.pause();
                        case 2 -> controller.step();
                        case 3 -> controller.playBatch(rng.nextInt(25) + 1);
                        case 4 -> controller.reset();
                        case 5 -> {
                            if (rng.nextBoolean()) controller.playToEnd();
                        }
                    }

                    assertTrue(controller.getCurrentStep() >= 0);
                    assertTrue(controller.getCurrentStep() <= controller.getTotalSteps());
                    assertNotNull(controller.getState());
                }
            });
            controller.pause();
        }

        @Test
        @DisplayName("Sequence without path transitions to COMPLETED without drawing final path")
        void sequenceWithoutPathFoundTransitionsSafely() {
            List<SearchEvent> noPath = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 1)),
                    SearchEvent.cellExplored(1, new Position(1, 1)),
                    SearchEvent.noPathFound(2)
            );
            controller.setEvents(noPath);

            controller.playToEnd();
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());
            assertTrue(canvas.getFinalPath().isEmpty(), "Canvas final path must remain strictly empty on NO_PATH_FOUND");
        }
    }

    @Nested
    @DisplayName("Speed Factor Extremes & Delta Time Clamping")
    class SpeedAndDeltaExtremesTests {

        @Test
        @DisplayName("Zero and negative speeds are clamped to positive minimum")
        void zeroAndNegativeSpeedsClamped() {
            controller.setSpeed(0.0);
            assertTrue(controller.getSpeed() >= 0.1, "Speed must be >= 0.1");

            controller.setSpeed(-100.0);
            assertTrue(controller.getSpeed() >= 0.1, "Speed must be >= 0.1");
        }

        @Test
        @DisplayName("Extreme speeds (1000x, 10,000x) scale monotonically without overflow")
        void extremeSpeedsScaleMonotonically() {
            controller.setSpeed(100.0);
            double rate100 = controller.getStepsPerSecond();

            controller.setSpeed(1000.0);
            double rate1000 = controller.getStepsPerSecond();

            controller.setSpeed(10_000.0);
            double rate10000 = controller.getStepsPerSecond();

            assertTrue(rate100 < rate1000);
            assertTrue(rate1000 < rate10000);
            assertTrue(Double.isFinite(rate10000));
        }

        @Test
        @DisplayName("NaN and Infinite speeds are safely guarded to finite positive values")
        void nanAndInfiniteSpeedsGuarded() {
            controller.setSpeed(Double.NaN);
            assertFalse(Double.isNaN(controller.getSpeed()), "Speed must not be NaN");
            assertTrue(controller.getSpeed() >= 0.1);

            controller.setSpeed(Double.POSITIVE_INFINITY);
            assertTrue(Double.isFinite(controller.getSpeed()), "Speed must be finite");

            controller.setSpeed(Double.NEGATIVE_INFINITY);
            assertTrue(Double.isFinite(controller.getSpeed()), "Speed must be finite");
            assertTrue(controller.getSpeed() >= 0.1);
        }

        @Test
        @DisplayName("Large delta times (dt > 5.0s freeze) clamp to 0.1s preventing burst skipping")
        void largeDeltaTimeClampingPreventsFrameStutterBurst() throws Exception {
            Method frameMethod = PlaybackController.class.getDeclaredMethod("onAnimationFrame", long.class);
            frameMethod.setAccessible(true);

            List<SearchEvent> events = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                events.add(SearchEvent.cellExplored(i, new Position(1, i + 1)));
            }
            controller.setEvents(events);
            controller.setSpeed(20.0); // ~70 steps/second
            controller.play();

            // First frame at t = 1.0s
            long t1 = 1_000_000_000L;
            frameMethod.invoke(controller, t1);
            assertEquals(0, controller.getCurrentStep());

            // Second frame after 10.0s suspend (10 billion ns)
            long t2 = t1 + 10_000_000_000L;
            frameMethod.invoke(controller, t2);

            int stepAfterFreeze = controller.getCurrentStep();
            // With 0.1s clamp, 0.1 * 70 = 7 steps. Without clamp, 10s * 70 = 700 steps (would exhaust all 200 events).
            assertTrue(stepAfterFreeze <= 15,
                    "Delta time clamp must limit progression after 10s freeze to ~7 steps, but was " + stepAfterFreeze);

            controller.pause();
        }
    }

    @Nested
    @DisplayName("Deferred Final Path Reveal Invariant")
    class DeferredFinalPathInvariantTests {

        @Test
        @DisplayName("Signal Orange final path is strictly suppressed during every single exploration event")
        void deferredPathStrictlySuppressedDuringExploration() {
            SearchResult result = new AStarSearch().solve(maze);
            assertTrue(result.pathFound());

            controller.setEvents(result.events());
            int total = result.events().size();

            int pathFoundIdx = -1;
            for (int i = 0; i < total; i++) {
                if (result.events().get(i).type() == com.mazelab.event.EventType.PATH_FOUND) {
                    pathFoundIdx = i;
                    break;
                }
            }
            assertTrue(pathFoundIdx > 0);

            // Step through all exploration events
            for (int i = 0; i < pathFoundIdx; i++) {
                controller.step();
                assertTrue(canvas.getFinalPath().isEmpty(),
                        "Final path must remain strictly empty at step " + i + " before PATH_FOUND");
            }

            // Step the PATH_FOUND event
            controller.step();
            assertFalse(canvas.getFinalPath().isEmpty(), "Final path must appear when PATH_FOUND is processed");
            assertEquals(result.path(), canvas.getFinalPath());
        }

        @Test
        @DisplayName("Exploration-only sequence never reveals final path even when played to end")
        void explorationOnlySequenceNeverRevealsPath() {
            List<SearchEvent> events = new ArrayList<>();
            for (int i = 0; i < 100; i++) {
                events.add(SearchEvent.cellExplored(i, new Position(i % 10, i / 10)));
            }
            controller.setEvents(events);
            controller.playToEnd();

            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());
            assertTrue(canvas.getFinalPath().isEmpty());
        }

        @Test
        @DisplayName("PATH_FOUND event with null or empty path handles gracefully without exceptions")
        void pathFoundWithNullOrEmptyPathHandledSafely() {
            List<SearchEvent> events = List.of(
                    SearchEvent.frontierAdded(0, new Position(1, 1)),
                    SearchEvent.pathFound(1, List.of())
            );
            controller.setEvents(events);

            assertDoesNotThrow(() -> controller.playToEnd());
            assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());
            assertTrue(canvas.getFinalPath().isEmpty());
        }
    }
}
