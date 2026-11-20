package com.mazelab.controller;

import com.mazelab.JavaFxTestSupport;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.SearchResult;
import com.mazelab.view.ComparisonChartView;
import com.mazelab.view.MazeCanvas;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("MainController Playback & Dashboard Integration Tests")
class MainControllerIntegrationTest {

    @BeforeAll
    static void initJavaFx() {
        JavaFxTestSupport.ensurePlatformInitialized();
    }

    private MainController controller;
    private MazeCanvas canvas;
    private PlaybackController playbackController;
    private ComparisonChartView chartView;

    @BeforeEach
    void setUp() {
        controller = new MainController();
        canvas = new MazeCanvas(400, 400);
        playbackController = new PlaybackController(canvas);
        chartView = new ComparisonChartView();

        controller.setPlaybackController(playbackController);
        controller.setComparisonChartView(chartView);
        controller.generateAndRenderMaze(15, 15, 42L);
    }

    @Test
    @DisplayName("Initial maze generation renders maze and initializes playback controller")
    void initialMazeGenerated() {
        assertNotNull(controller.getCurrentMaze());
        assertEquals(15, controller.getCurrentMaze().getRows());
        assertEquals(15, controller.getCurrentMaze().getCols());
        assertEquals(42L, controller.getCurrentSeed());
        assertEquals(AlgorithmType.BFS, controller.getSelectedAlgorithm());

        assertEquals(PlaybackController.PlaybackState.IDLE, playbackController.getState());
        assertEquals(0, playbackController.getCurrentStep());
    }

    @Test
    @DisplayName("solveCurrentMaze solves maze, records events, and populates PlaybackController")
    void solveCurrentMazePopulatesPlayback() {
        SearchResult result = controller.solveCurrentMaze();
        assertNotNull(result);
        assertTrue(result.pathFound());
        assertNotNull(controller.getLastSearchResult());

        // PlaybackController has events
        assertEquals(result.events().size(), playbackController.getTotalSteps());
        assertEquals(PlaybackController.PlaybackState.IDLE, playbackController.getState());

        // Step through playback
        playbackController.step();
        assertEquals(PlaybackController.PlaybackState.PAUSED, playbackController.getState());
        assertEquals(1, playbackController.getCurrentStep());
    }

    @Test
    @DisplayName("selectAlgorithm updates algorithm and invalidates active playback")
    void selectAlgorithmInvalidatesPlayback() {
        controller.solveCurrentMaze();
        playbackController.step();
        assertEquals(1, playbackController.getCurrentStep());

        controller.selectAlgorithm(AlgorithmType.ASTAR);
        assertEquals(AlgorithmType.ASTAR, controller.getSelectedAlgorithm());

        // Playback state is reset and invalidated
        assertEquals(PlaybackController.PlaybackState.IDLE, playbackController.getState());
        assertEquals(0, playbackController.getCurrentStep());
        assertEquals(0, playbackController.getTotalSteps());
        assertTrue(canvas.getFinalPath().isEmpty());
    }

    @Test
    @DisplayName("generateAndRenderMaze resets and invalidates previous playback and overlays")
    void regenerationInvalidatesPlayback() {
        controller.solveCurrentMaze();
        playbackController.playToEnd();
        assertEquals(PlaybackController.PlaybackState.COMPLETED, playbackController.getState());

        // Regenerate maze
        controller.generateAndRenderMaze(21, 21, 999L);
        assertEquals(21, controller.getCurrentMaze().getRows());
        assertEquals(21, controller.getCurrentMaze().getCols());

        assertEquals(PlaybackController.PlaybackState.IDLE, playbackController.getState());
        assertEquals(0, playbackController.getCurrentStep());
        assertEquals(0, playbackController.getTotalSteps());
        assertTrue(canvas.getFinalPath().isEmpty());
    }

    @Test
    @DisplayName("invalidatePlaybackState clears overlays, pointer, and events")
    void invalidatePlaybackStateClearsAll() {
        controller.solveCurrentMaze();
        playbackController.playToEnd();

        controller.invalidatePlaybackState();
        assertEquals(PlaybackController.PlaybackState.IDLE, playbackController.getState());
        assertEquals(0, playbackController.getCurrentStep());
        assertEquals(0, playbackController.getTotalSteps());
        assertTrue(canvas.getFinalPath().isEmpty());
    }
}
