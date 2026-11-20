package com.mazelab.controller;

import com.mazelab.JavaFxTestSupport;
import com.mazelab.db.DatabaseManager;
import com.mazelab.db.ExecutionLogDao;
import com.mazelab.db.ExecutionLogRecord;
import com.mazelab.db.MazeDao;
import com.mazelab.db.SavedMazeRecord;
import com.mazelab.model.Maze;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.SearchResult;
import com.mazelab.view.ComparisonChartView;
import com.mazelab.view.MazeCanvas;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("MainController Storage & Telemetry Integration Tests")
class MainControllerStorageIntegrationTest {

    @BeforeAll
    static void initJavaFx() {
        JavaFxTestSupport.ensurePlatformInitialized();
    }

    private DatabaseManager dbManager;
    private MazeDao mazeDao;
    private ExecutionLogDao logDao;
    private MainController controller;

    @BeforeEach
    void setUp() {
        dbManager = new DatabaseManager("jdbc:sqlite::memory:");
        mazeDao = new MazeDao(dbManager);
        logDao = new ExecutionLogDao(dbManager);

        controller = new MainController();
        controller.setMazeDao(mazeDao);
        controller.setExecutionLogDao(logDao);
        controller.setMazeCanvas(new MazeCanvas(300, 300));
        controller.setPlaybackController(new PlaybackController(controller.getMazeCanvas()));
        controller.setComparisonChartView(new ComparisonChartView());

        controller.generateAndRenderMaze(15, 15, 42L);
    }

    @AfterEach
    void tearDown() {
        if (dbManager != null) {
            dbManager.close();
        }
    }

    @Test
    @DisplayName("solveCurrentMaze automatically logs search telemetry to SQLite database")
    void solveCurrentMazeLogsToDatabase() {
        SearchResult result = controller.solveCurrentMaze();
        assertNotNull(result);
        assertTrue(result.pathFound());

        List<ExecutionLogRecord> logs = logDao.getRecentLogs(10);
        assertFalse(logs.isEmpty(), "Execution should be automatically recorded in DB");

        ExecutionLogRecord record = logs.get(0);
        assertEquals(AlgorithmType.BFS.getDisplayName(), record.algorithm());
        assertEquals(15, record.rows());
        assertEquals(15, record.cols());
        assertEquals(42L, record.seed());
        assertTrue(record.pathFound());
        assertEquals(result.exploredCount(), record.exploredCount());
        assertEquals(result.getPathLength(), record.pathLength());
    }

    @Test
    @DisplayName("Multiple algorithm solves accumulate logs and clearLogs empties them")
    void multipleSolvesAndClearLogs() {
        controller.selectAlgorithm(AlgorithmType.BFS);
        controller.solveCurrentMaze();

        controller.selectAlgorithm(AlgorithmType.ASTAR);
        controller.solveCurrentMaze();

        List<ExecutionLogRecord> logs = logDao.getRecentLogs(10);
        assertEquals(2, logs.size());

        controller.onClearLogsClicked();
        assertTrue(logDao.getRecentLogs(10).isEmpty());
    }

    @Test
    @DisplayName("Saving and loading maze via DAO updates controller active maze")
    void saveAndLoadMazeViaController() {
        Maze initialMaze = controller.getCurrentMaze();
        assertNotNull(initialMaze);

        long savedId = mazeDao.saveMaze("Controller Test Maze", initialMaze, controller.getCurrentSeed(), "DFS");
        assertTrue(savedId > 0);

        List<SavedMazeRecord> records = mazeDao.getAllSavedMazes();
        assertEquals(1, records.size());
        assertEquals("Controller Test Maze", records.get(0).name());

        // Alter current maze to something else
        controller.generateAndRenderMaze(25, 25, 999L);
        assertEquals(25, controller.getCurrentMaze().getRows());

        // Reload saved maze
        var opt = mazeDao.getMazeById(savedId);
        assertTrue(opt.isPresent());
        controller.setMaze(opt.get());

        assertEquals(15, controller.getCurrentMaze().getRows());
        assertEquals(15, controller.getCurrentMaze().getCols());
    }

    @Test
    @DisplayName("FXML view loads successfully with 4-tab sidebar, HUD, and 3-tab center viewport")
    void fxmlLoadingValidation() throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("/com/mazelab/view/main-view.fxml"));
        Parent root = loader.load();
        assertNotNull(root);

        MainController fxmlController = loader.getController();
        assertNotNull(fxmlController);

        // Sidebar tab pane and its 4 tabs
        TabPane sidebarTabs = (TabPane) root.lookup("#sidebarTabPane");
        assertNotNull(sidebarTabs);
        assertEquals(4, sidebarTabs.getTabs().size(), "Sidebar should have BUILD, SOLVE, STUDIO, STORAGE tabs");
        assertEquals("BUILD", sidebarTabs.getTabs().get(0).getText());
        assertEquals("SOLVE", sidebarTabs.getTabs().get(1).getText());
        assertEquals("STUDIO", sidebarTabs.getTabs().get(2).getText());
        assertEquals("STORAGE", sidebarTabs.getTabs().get(3).getText());

        // Center main tab pane and its 3 tabs
        TabPane mainTabs = (TabPane) root.lookup("#mainTabPane");
        assertNotNull(mainTabs);
        assertEquals(3, mainTabs.getTabs().size(), "Main viewport should have MAZE, COMPARISON, DATABASE tabs");

        // Verify tables are injected in controller
        assertNotNull(fxmlController.getSavedMazesTable(), "Saved mazes TableView should be injected via FXML");
        assertNotNull(fxmlController.getExecutionLogsTable(), "Execution logs TableView should be injected via FXML");
    }
}
