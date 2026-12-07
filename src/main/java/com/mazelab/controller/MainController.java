package com.mazelab.controller;

import com.mazelab.generator.BraidSupport;
import com.mazelab.generator.KruskalGenerator;
import com.mazelab.generator.MazeGenerator;
import com.mazelab.generator.PrimGenerator;
import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.generator.RecursiveDivisionGenerator;
import com.mazelab.generator.ScenarioFactory;
import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.MazeDimensions;
import com.mazelab.model.MazeSerialization;
import com.mazelab.model.Position;
import com.mazelab.service.ComparisonBenchmarkTask;
import com.mazelab.service.MazeGenerationTask;
import com.mazelab.service.MazeSolverTask;
import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.db.AlgorithmStats;
import com.mazelab.db.DatabaseManager;
import com.mazelab.db.ExecutionLogDao;
import com.mazelab.db.ExecutionLogRecord;
import com.mazelab.db.MazeDao;
import com.mazelab.db.SavedMazeRecord;
import com.mazelab.io.SystemFileManager;
import com.mazelab.solver.BidirectionalBfs;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.DepthFirstSearch;
import com.mazelab.solver.DijkstraSearch;
import com.mazelab.solver.GreedyBestFirstSearch;
import com.mazelab.solver.MazeSolver;
import com.mazelab.solver.SearchResult;
import com.mazelab.view.ComparisonChartView;
import com.mazelab.view.MazeCanvas;
import javafx.application.Platform;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.Slider;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.stage.FileChooser;
import javafx.util.StringConverter;

import java.io.File;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;

/**
 * Primary desktop UI controller for MazeLab.
 * Coordinates user configuration, algorithm selection, non-blocking background tasks,
 * canvas rendering, playback animation replay, and algorithmic comparison dashboard.
 */
public class MainController {

    public static final int DEFAULT_ROWS = MazeDimensions.MEDIUM_ROWS; // 31
    public static final int DEFAULT_COLS = MazeDimensions.MEDIUM_COLS; // 31
    public static final long DEFAULT_SEED = 42L;

    public static final int MIN_ALLOWED_DIMENSION = 5;
    public static final int MAX_ALLOWED_DIMENSION = 201;

    // Viewport & Tabs
    @FXML private TabPane sidebarTabPane;
    @FXML private TabPane mainTabPane;
    @FXML private Tab tabMaze;
    @FXML private Tab tabComparison;
    @FXML private Tab tabDatabase;
    @FXML private StackPane canvasContainer;
    @FXML private MazeCanvas mazeCanvas;
    @FXML private StackPane comparisonContainer;

    // Configuration Inputs & Buttons
    @FXML private TextField rowsField;
    @FXML private TextField colsField;
    @FXML private TextField seedField;
    @FXML private Button btnPreset15;
    @FXML private Button btnPreset31;
    @FXML private Button btnPreset51;
    @FXML private Button btnRandomSeed;
    @FXML private Button btnGenerate;
    @FXML private Label validationErrorLabel;

    // Algorithm Selection
    @FXML private ComboBox<AlgorithmType> algorithmSelector;

    // New Generator & Scenario Controls
    @FXML private Button btnGenDfs;
    @FXML private Button btnGenKruskal;
    @FXML private Button btnGenPrim;
    @FXML private Button btnGenRecDiv;
    @FXML private Button btnScenarioTrap;
    @FXML private Button btnScenarioArena;
    @FXML private Button btnBraidMaze;

    // Playback Engine Controls
    @FXML private Button btnSolvePlay;
    @FXML private Button btnReset;
    @FXML private Button btnStep;
    @FXML private Button btnPlay;
    @FXML private Slider speedSlider;
    @FXML private Label speedLabel;
    @FXML private Slider timelineSlider;
    @FXML private Label scrubberLabel;
    @FXML private ToggleButton btnToggleHeatmap;

    // Canvas Sandbox & Edit Controls
    @FXML private ToggleGroup editModeGroup;
    @FXML private ToggleButton btnModeView;
    @FXML private ToggleButton btnModeDrawWall;
    @FXML private ToggleButton btnModeEraseWall;
    @FXML private ToggleButton btnModeMoveStart;
    @FXML private ToggleButton btnModeMoveGoal;
    @FXML private Button btnExportAscii;
    @FXML private Button btnClearWalls;

    public enum EditMode {
        VIEW,
        DRAW_WALL,
        ERASE_WALL,
        SET_START,
        SET_GOAL
    }

    private EditMode currentEditMode = EditMode.VIEW;
    private boolean updatingTimeline;

    // Execution Metrics Display
    @FXML private Label metricStatus;
    @FXML private Label metricDuration;
    @FXML private Label metricExplored;
    @FXML private Label metricFrontier;
    @FXML private Label metricPathLength;

    // Benchmark Comparison
    @FXML private Button btnCompareAll;

    // Bottom Telemetry & Status
    @FXML private Label statusLabel;
    @FXML private ProgressBar taskProgressBar;
    @FXML private Label mazeInfoLabel;

    // Educational Algorithm Intel
    @FXML private Label algorithmOverviewTitle;
    @FXML private Label algorithmOverviewDesc;
    @FXML private Label guaranteeBadge;
    @FXML private Label dataStructureBadge;

    // Storage & Persistence Controls (SQLite DB & File System)
    @FXML private TextField saveMazeNameField;
    @FXML private Button btnSaveToDb;
    @FXML private TableView<SavedMazeRecord> savedMazesTable;
    @FXML private TableColumn<SavedMazeRecord, String> colMazeName;
    @FXML private TableColumn<SavedMazeRecord, String> colMazeDimensions;
    @FXML private TableColumn<SavedMazeRecord, String> colMazeGenerator;
    @FXML private TableColumn<SavedMazeRecord, String> colMazeDate;
    @FXML private Button btnLoadFromDb;
    @FXML private Button btnDeleteFromDb;
    @FXML private Button btnOpenFile;
    @FXML private Button btnSaveFile;
    @FXML private Button btnExportCsv;
    @FXML private Button btnExportPng;

    // Database Telemetry Tab Controls
    @FXML private TableView<ExecutionLogRecord> executionLogsTable;
    @FXML private TableColumn<ExecutionLogRecord, Number> colLogId;
    @FXML private TableColumn<ExecutionLogRecord, String> colLogAlgo;
    @FXML private TableColumn<ExecutionLogRecord, Number> colLogExplored;
    @FXML private TableColumn<ExecutionLogRecord, Number> colLogFrontier;
    @FXML private TableColumn<ExecutionLogRecord, Number> colLogLength;
    @FXML private TableColumn<ExecutionLogRecord, String> colLogDuration;
    @FXML private TableColumn<ExecutionLogRecord, String> colLogFound;
    @FXML private TableColumn<ExecutionLogRecord, String> colLogDate;
    @FXML private Button btnClearLogs;

    // Core Engine, Database DAOs & Services
    private MazeGenerator generator = new RandomizedDfsGenerator();
    private Maze currentMaze;
    private AlgorithmType selectedAlgorithm = AlgorithmType.BFS;
    private long currentSeed = DEFAULT_SEED;
    private final Random rng = new Random();

    private PlaybackController playbackController;
    private ComparisonChartView comparisonChartView;
    private SearchResult lastSearchResult;
    private Map<AlgorithmType, SearchResult> lastComparisonResults;
    private Task<?> activeTask;

    private MazeDao mazeDao = new MazeDao();
    private ExecutionLogDao executionLogDao = new ExecutionLogDao();

    /**
     * Initializes the controller, sets up UI event bindings, and renders the default maze.
     */
    @FXML
    public void initialize() {
        setupCanvas();
        setupPlaybackEngine();
        setupComparisonDashboard();
        setupPresets();
        setupAdvancedGenerators();
        setupCanvasEditing();
        setupTimelineScrubber();
        setupAlgorithmSelection();
        setupInputDefaults();
        setupStorageTab();
        setupDatabaseTelemetryView();

        // Generate initial default maze synchronously
        generateAndRenderMaze(DEFAULT_ROWS, DEFAULT_COLS, DEFAULT_SEED);
    }

    private void setupCanvas() {
        if (mazeCanvas == null && canvasContainer != null) {
            mazeCanvas = new MazeCanvas();
            canvasContainer.getChildren().add(mazeCanvas);
        }

        if (mazeCanvas != null) {
            mazeCanvas.setOnMousePressed(this::handleCanvasMouse);
            mazeCanvas.setOnMouseDragged(this::handleCanvasMouse);
        }

        if (canvasContainer != null && mazeCanvas != null) {
            canvasContainer.widthProperty().addListener((obs, oldW, newW) -> {
                mazeCanvas.setWidth(newW.doubleValue());
                mazeCanvas.redraw();
            });
            canvasContainer.heightProperty().addListener((obs, oldH, newH) -> {
                mazeCanvas.setHeight(newH.doubleValue());
                mazeCanvas.redraw();
            });
        }
    }

    private void setupPlaybackEngine() {
        if (playbackController == null && mazeCanvas != null) {
            playbackController = new PlaybackController(mazeCanvas);
        }

        if (playbackController != null) {
            playbackController.setOnStateChanged(this::updatePlaybackUI);
            playbackController.setOnStepChanged(this::updateStepProgressUI);
            playbackController.setOnCompleted(() -> {
                if (lastSearchResult != null && activeTask == null) {
                    showSearchOutcome(lastSearchResult, "Replay complete");
                }
            });
        }

        if (btnSolvePlay != null) {
            btnSolvePlay.setOnAction(e -> onSolvePlayClicked());
        }
        if (btnReset != null) {
            btnReset.setOnAction(e -> onResetClicked());
        }
        if (btnStep != null) {
            btnStep.setOnAction(e -> onStepClicked());
        }
        if (btnPlay != null) {
            btnPlay.setOnAction(e -> {
                if (playbackController.getState() == PlaybackController.PlaybackState.PLAYING) {
                    onPauseClicked();
                } else {
                    onPlayClicked();
                }
            });
        }

        if (speedSlider != null) {
            speedSlider.setValue(PlaybackController.DEFAULT_SPEED);
            speedSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
                double speedVal = newVal.doubleValue();
                if (playbackController != null) {
                    playbackController.setSpeed(speedVal);
                }
                if (speedLabel != null && playbackController != null) {
                    speedLabel.setText(String.format("%.0f/s", playbackController.getStepsPerSecond()));
                }
            });
        }

        updatePlaybackUI();
    }

    private void setupComparisonDashboard() {
        if (comparisonChartView == null && comparisonContainer != null) {
            comparisonChartView = new ComparisonChartView();
            comparisonContainer.getChildren().add(comparisonChartView);
        }

        if (btnCompareAll != null) {
            btnCompareAll.setOnAction(e -> onCompareAllClicked());
        }
    }

    private void setupPresets() {
        if (btnPreset15 != null) {
            btnPreset15.setOnAction(e -> applyPreset(MazeDimensions.SMALL_ROWS, MazeDimensions.SMALL_COLS));
        }
        if (btnPreset31 != null) {
            btnPreset31.setOnAction(e -> applyPreset(MazeDimensions.MEDIUM_ROWS, MazeDimensions.MEDIUM_COLS));
        }
        if (btnPreset51 != null) {
            btnPreset51.setOnAction(e -> applyPreset(MazeDimensions.LARGE_ROWS, MazeDimensions.LARGE_COLS));
        }
        if (btnRandomSeed != null) {
            btnRandomSeed.setOnAction(e -> randomizeSeed());
        }
        if (btnGenerate != null) {
            btnGenerate.setOnAction(e -> onGenerateClicked());
        }
    }

    private void setupAlgorithmSelection() {
        if (algorithmSelector != null) {
            algorithmSelector.getItems().setAll(AlgorithmType.values());
            algorithmSelector.setConverter(new StringConverter<>() {
                @Override
                public String toString(AlgorithmType algorithm) {
                    return algorithm == null ? "" : algorithm.getDisplayName();
                }

                @Override
                public AlgorithmType fromString(String text) {
                    return algorithmSelector.getItems().stream()
                            .filter(algorithm -> algorithm.getDisplayName().equals(text))
                            .findFirst().orElse(null);
                }
            });
            algorithmSelector.setValue(selectedAlgorithm);
            algorithmSelector.valueProperty().addListener((obs, oldValue, newValue) -> {
                if (newValue != null && newValue != selectedAlgorithm) {
                    selectAlgorithm(newValue);
                }
            });
        }
        updateAlgorithmOverview(selectedAlgorithm);
    }

    private void setupAdvancedGenerators() {
        if (btnGenDfs != null) {
            btnGenDfs.setOnAction(e -> {
                this.generator = new RandomizedDfsGenerator();
                onGenerateClicked();
            });
        }
        if (btnGenKruskal != null) {
            btnGenKruskal.setOnAction(e -> {
                this.generator = new KruskalGenerator();
                onGenerateClicked();
            });
        }
        if (btnGenPrim != null) {
            btnGenPrim.setOnAction(e -> {
                this.generator = new PrimGenerator();
                onGenerateClicked();
            });
        }
        if (btnGenRecDiv != null) {
            btnGenRecDiv.setOnAction(e -> {
                this.generator = new RecursiveDivisionGenerator();
                onGenerateClicked();
            });
        }
        if (btnScenarioTrap != null) {
            btnScenarioTrap.setOnAction(e -> {
                int r = currentMaze != null ? currentMaze.getRows() : DEFAULT_ROWS;
                int c = currentMaze != null ? currentMaze.getCols() : DEFAULT_COLS;
                setMaze(ScenarioFactory.createHorseshoeTrap(r, c));
                updateStatus("BENCHMARK LOADED: The Horseshoe Trap (Local Minima Challenge)");
            });
        }
        if (btnScenarioArena != null) {
            btnScenarioArena.setOnAction(e -> {
                int r = currentMaze != null ? currentMaze.getRows() : DEFAULT_ROWS;
                int c = currentMaze != null ? currentMaze.getCols() : DEFAULT_COLS;
                setMaze(ScenarioFactory.createOpenArena(r, c));
                updateStatus("BENCHMARK LOADED: Open Arena");
            });
        }
        if (btnBraidMaze != null) {
            btnBraidMaze.setOnAction(e -> {
                if (currentMaze != null) {
                    setMaze(BraidSupport.braid(currentMaze, 0.35, currentSeed));
                    updateStatus("BRAIDED MAZE: Eliminated dead ends to form alternative loops");
                }
            });
        }
    }

    private void setupCanvasEditing() {
        if (editModeGroup != null) {
            editModeGroup.selectedToggleProperty().addListener((obs, oldVal, newVal) -> {
                if (newVal == btnModeDrawWall) {
                    currentEditMode = EditMode.DRAW_WALL;
                    updateStatus("SANDBOX MODE: Draw Wall (Click/drag to place obstacles)");
                } else if (newVal == btnModeEraseWall) {
                    currentEditMode = EditMode.ERASE_WALL;
                    updateStatus("SANDBOX MODE: Erase Wall (Click/drag to carve passages)");
                } else if (newVal == btnModeMoveStart) {
                    currentEditMode = EditMode.SET_START;
                    updateStatus("SANDBOX MODE: Relocate Start Pin (Click open cell)");
                } else if (newVal == btnModeMoveGoal) {
                    currentEditMode = EditMode.SET_GOAL;
                    updateStatus("SANDBOX MODE: Relocate Goal Pin (Click open cell)");
                } else {
                    currentEditMode = EditMode.VIEW;
                    updateStatus("SANDBOX MODE: Inspect Mode");
                }
            });
        }

        if (btnExportAscii != null) {
            btnExportAscii.setOnAction(e -> {
                if (currentMaze != null) {
                    String ascii = MazeSerialization.toAscii(currentMaze);
                    ClipboardContent content = new ClipboardContent();
                    content.putString(ascii);
                    Clipboard.getSystemClipboard().setContent(content);
                    updateStatus("ASCII MAZE EXPORTED & COPIED TO SYSTEM CLIPBOARD");
                }
            });
        }

        if (btnClearWalls != null) {
            btnClearWalls.setOnAction(e -> {
                if (currentMaze != null) {
                    setMaze(ScenarioFactory.createOpenArena(currentMaze.getRows(), currentMaze.getCols()));
                    updateStatus("ARENA MODE: Cleared all interior obstacles");
                }
            });
        }
    }

    private void setupTimelineScrubber() {
        if (timelineSlider != null) {
            timelineSlider.setBlockIncrement(1);
            timelineSlider.valueProperty().addListener((obs, oldVal, newVal) -> {
                int step = (int) Math.round(newVal.doubleValue());
                if (!updatingTimeline && playbackController != null && step != playbackController.getCurrentStep()) {
                    playbackController.seekToStep(step);
                }
            });
            timelineSlider.valueChangingProperty().addListener((obs, wasChanging, changing) -> {
                if (!changing && playbackController != null) {
                    updateStepProgressUI(playbackController.getCurrentStep());
                }
            });
        }

        if (btnToggleHeatmap != null && mazeCanvas != null) {
            btnToggleHeatmap.setOnAction(e -> mazeCanvas.setHeatmapMode(btnToggleHeatmap.isSelected()));
        }
    }

    private void handleCanvasMouse(MouseEvent e) {
        if (mazeCanvas == null || currentMaze == null || currentEditMode == EditMode.VIEW) {
            return;
        }
        Position pos = mazeCanvas.screenToCell(e.getX(), e.getY());
        if (pos == null || !currentMaze.isInBounds(pos)) {
            return;
        }

        int r = pos.row();
        int c = pos.col();

        // Perimeter boundary walls cannot be altered
        if (r == 0 || r == currentMaze.getRows() - 1 || c == 0 || c == currentMaze.getCols() - 1) {
            return;
        }

        switch (currentEditMode) {
            case DRAW_WALL -> {
                if (currentMaze.isOpen(r, c) && !pos.equals(currentMaze.getStart()) && !pos.equals(currentMaze.getGoal())) {
                    setMaze(currentMaze.withCell(r, c, CellType.WALL));
                    updateStatus(String.format("EDITED: Placed wall at (%d, %d)", r, c));
                }
            }
            case ERASE_WALL -> {
                if (currentMaze.isWall(r, c)) {
                    setMaze(currentMaze.withCell(r, c, CellType.OPEN));
                    updateStatus(String.format("EDITED: Carved passage at (%d, %d)", r, c));
                }
            }
            case SET_START -> {
                if (currentMaze.isOpen(r, c) && !pos.equals(currentMaze.getGoal())) {
                    setMaze(currentMaze.withStartAndGoal(pos, currentMaze.getGoal()));
                    updateStatus(String.format("START RELOCATED: (%d, %d)", r, c));
                }
            }
            case SET_GOAL -> {
                if (currentMaze.isOpen(r, c) && !pos.equals(currentMaze.getStart())) {
                    setMaze(currentMaze.withStartAndGoal(currentMaze.getStart(), pos));
                    updateStatus(String.format("GOAL RELOCATED: (%d, %d)", r, c));
                }
            }
            case VIEW -> {}
        }
    }

    public void setMaze(Maze newMaze) {
        if (newMaze == null) return;
        cancelActiveTask();
        this.currentMaze = newMaze;
        if (mazeCanvas != null) {
            mazeCanvas.renderMaze(newMaze);
        }
        invalidatePlaybackState();
        lastComparisonResults = null;
        if (comparisonChartView != null && !comparisonChartView.getTableData().isEmpty()) {
            comparisonChartView.updateResults(Map.of());
        }
        updateTaskControls();
        updateMazeInfoLabel();
    }

    private void updateMazeInfoLabel() {
        if (mazeInfoLabel != null && currentMaze != null) {
            mazeInfoLabel.setText(String.format("%dx%d Grid | Start (%d,%d) | Goal (%d,%d)",
                    currentMaze.getRows(), currentMaze.getCols(),
                    currentMaze.getStart().row(), currentMaze.getStart().col(),
                    currentMaze.getGoal().row(), currentMaze.getGoal().col()));
        }
    }

    private void setupInputDefaults() {
        if (rowsField != null) rowsField.setText(String.valueOf(DEFAULT_ROWS));
        if (colsField != null) colsField.setText(String.valueOf(DEFAULT_COLS));
        if (seedField != null) seedField.setText(String.valueOf(DEFAULT_SEED));
        if (validationErrorLabel != null) {
            validationErrorLabel.setVisible(false);
            validationErrorLabel.setManaged(false);
        }
    }

    private void setupStorageTab() {
        if (colMazeName != null) {
            colMazeName.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().name()));
        }
        if (colMazeDimensions != null) {
            colMazeDimensions.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().rows() + "x" + data.getValue().cols()));
        }
        if (colMazeGenerator != null) {
            colMazeGenerator.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().generator()));
        }
        if (colMazeDate != null) {
            colMazeDate.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().createdAt()));
        }

        if (btnSaveToDb != null) {
            btnSaveToDb.setOnAction(e -> onSaveToDbClicked());
        }
        if (btnLoadFromDb != null) {
            btnLoadFromDb.setOnAction(e -> onLoadFromDbClicked());
        }
        if (btnDeleteFromDb != null) {
            btnDeleteFromDb.setOnAction(e -> onDeleteFromDbClicked());
        }

        if (btnOpenFile != null) {
            btnOpenFile.setOnAction(e -> onOpenFileClicked());
        }
        if (btnSaveFile != null) {
            btnSaveFile.setOnAction(e -> onSaveFileClicked());
        }
        if (btnExportCsv != null) {
            btnExportCsv.setOnAction(e -> onExportCsvClicked());
        }
        if (btnExportPng != null) {
            btnExportPng.setOnAction(e -> onExportPngClicked());
        }

        refreshSavedMazesTable();
    }

    private void setupDatabaseTelemetryView() {
        if (colLogId != null) {
            colLogId.setCellValueFactory(data -> new SimpleLongProperty(data.getValue().id()));
        }
        if (colLogAlgo != null) {
            colLogAlgo.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().algorithm()));
        }
        if (colLogExplored != null) {
            colLogExplored.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().exploredCount()));
        }
        if (colLogFrontier != null) {
            colLogFrontier.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().frontierCount()));
        }
        if (colLogLength != null) {
            colLogLength.setCellValueFactory(data -> new SimpleIntegerProperty(data.getValue().pathLength()));
        }
        if (colLogDuration != null) {
            colLogDuration.setCellValueFactory(data -> new SimpleStringProperty(String.format(java.util.Locale.US, "%.2f ms", data.getValue().durationMs())));
        }
        if (colLogFound != null) {
            colLogFound.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().pathFound() ? "YES" : "NO"));
        }
        if (colLogDate != null) {
            colLogDate.setCellValueFactory(data -> new SimpleStringProperty(data.getValue().executedAt()));
        }

        if (btnClearLogs != null) {
            btnClearLogs.setOnAction(e -> onClearLogsClicked());
        }

        refreshExecutionLogsTable();
    }

    public void onSaveToDbClicked() {
        if (currentMaze == null) {
            showValidationError("No maze generated to save.");
            return;
        }

        String name = (saveMazeNameField != null && !saveMazeNameField.getText().trim().isEmpty())
                ? saveMazeNameField.getText().trim()
                : "Maze-" + currentMaze.getRows() + "x" + currentMaze.getCols() + "-" + (System.currentTimeMillis() % 10000);

        try {
            String genName = (generator != null) ? generator.getClass().getSimpleName().replace("Generator", "") : "Custom";
            long id = mazeDao.saveMaze(name, currentMaze, currentSeed, genName);
            if (saveMazeNameField != null) {
                saveMazeNameField.clear();
            }
            refreshSavedMazesTable();
            updateStatus(String.format("SAVED TO SQLITE DB // ID: %d // '%s'", id, name));
        } catch (Exception ex) {
            updateStatus("DATABASE SAVE FAILED: " + ex.getMessage());
        }
    }

    public void onLoadFromDbClicked() {
        if (savedMazesTable == null) return;
        SavedMazeRecord selected = savedMazesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            updateStatus("SELECT A SAVED MAZE ROW TO LOAD");
            return;
        }

        try {
            var mazeOpt = mazeDao.getMazeById(selected.id());
            if (mazeOpt.isPresent()) {
                Maze loaded = mazeOpt.get();
                setMaze(loaded);
                this.currentSeed = selected.seed();
                if (seedField != null) seedField.setText(String.valueOf(selected.seed()));
                if (rowsField != null) rowsField.setText(String.valueOf(loaded.getRows()));
                if (colsField != null) colsField.setText(String.valueOf(loaded.getCols()));
                if (mainTabPane != null && tabMaze != null) {
                    mainTabPane.getSelectionModel().select(tabMaze);
                }
                updateStatus(String.format("LOADED FROM DB // '%s' (%dx%d, Seed: %d)",
                        selected.name(), loaded.getRows(), loaded.getCols(), selected.seed()));
            } else {
                updateStatus("MAZE NOT FOUND IN DATABASE");
            }
        } catch (Exception ex) {
            updateStatus("DATABASE LOAD FAILED: " + ex.getMessage());
        }
    }

    public void onDeleteFromDbClicked() {
        if (savedMazesTable == null) return;
        SavedMazeRecord selected = savedMazesTable.getSelectionModel().getSelectedItem();
        if (selected == null) {
            updateStatus("SELECT A SAVED MAZE ROW TO DELETE");
            return;
        }

        try {
            boolean deleted = mazeDao.deleteMaze(selected.id());
            if (deleted) {
                refreshSavedMazesTable();
                updateStatus("DELETED FROM DB // '" + selected.name() + "'");
            }
        } catch (Exception ex) {
            updateStatus("DATABASE DELETE FAILED: " + ex.getMessage());
        }
    }

    public void onOpenFileClicked() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Open Maze File");
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Maze Files (*.maze, *.txt)", "*.maze", "*.txt"),
                new FileChooser.ExtensionFilter("All Files (*.*)", "*.*")
        );
        File defaultDir = SystemFileManager.getDefaultMazesDirectory();
        if (defaultDir.exists()) {
            chooser.setInitialDirectory(defaultDir);
        }

        javafx.stage.Window window = (btnOpenFile != null && btnOpenFile.getScene() != null)
                ? btnOpenFile.getScene().getWindow() : null;
        File file = chooser.showOpenDialog(window);
        if (file != null) {
            try {
                Maze loaded = SystemFileManager.loadMazeFromFile(file);
                setMaze(loaded);
                if (rowsField != null) rowsField.setText(String.valueOf(loaded.getRows()));
                if (colsField != null) colsField.setText(String.valueOf(loaded.getCols()));
                if (mainTabPane != null && tabMaze != null) {
                    mainTabPane.getSelectionModel().select(tabMaze);
                }
                updateStatus("FILE LOADED // " + file.getName());
            } catch (Exception ex) {
                updateStatus("FILE LOAD FAILED: " + ex.getMessage());
            }
        }
    }

    public void onSaveFileClicked() {
        if (currentMaze == null) {
            showValidationError("No maze generated to save.");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Save Maze to File System");
        chooser.setInitialFileName(String.format("maze_%dx%d_seed%d.maze", currentMaze.getRows(), currentMaze.getCols(), currentSeed));
        chooser.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("Maze Files (*.maze)", "*.maze"),
                new FileChooser.ExtensionFilter("Text Files (*.txt)", "*.txt")
        );
        File defaultDir = SystemFileManager.getDefaultMazesDirectory();
        if (defaultDir.exists()) {
            chooser.setInitialDirectory(defaultDir);
        }

        javafx.stage.Window window = (btnSaveFile != null && btnSaveFile.getScene() != null)
                ? btnSaveFile.getScene().getWindow() : null;
        File file = chooser.showSaveDialog(window);
        if (file != null) {
            try {
                SystemFileManager.saveMazeToFile(currentMaze, file);
                updateStatus("FILE SAVED // " + file.getName());
            } catch (Exception ex) {
                updateStatus("FILE SAVE FAILED: " + ex.getMessage());
            }
        }
    }

    public void onExportPngClicked() {
        if (mazeCanvas == null) {
            updateStatus("CANVAS UNAVAILABLE FOR PNG EXPORT");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Canvas Snapshot as PNG");
        chooser.setInitialFileName("mazelab_snapshot_" + (currentMaze != null ? currentMaze.getRows() + "x" + currentMaze.getCols() : "grid") + ".png");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG Image (*.png)", "*.png"));
        File defaultDir = SystemFileManager.getDefaultMazesDirectory();
        if (defaultDir.exists()) {
            chooser.setInitialDirectory(defaultDir);
        }

        javafx.stage.Window window = (btnExportPng != null && btnExportPng.getScene() != null)
                ? btnExportPng.getScene().getWindow() : null;
        File file = chooser.showSaveDialog(window);
        if (file != null) {
            try {
                SystemFileManager.exportCanvasToPng(mazeCanvas, file);
                updateStatus("PNG SNAPSHOT EXPORTED // " + file.getName());
            } catch (Exception ex) {
                updateStatus("PNG EXPORT FAILED: " + ex.getMessage());
            }
        }
    }

    public void onExportCsvClicked() {
        Map<AlgorithmType, SearchResult> toExport = (lastComparisonResults != null && !lastComparisonResults.isEmpty())
                ? lastComparisonResults
                : (lastSearchResult != null ? Map.of(lastSearchResult.algorithm(), lastSearchResult) : null);

        if (toExport == null) {
            updateStatus("NO TELEMETRY AVAILABLE TO EXPORT. SOLVE A MAZE OR RUN BENCHMARK FIRST.");
            return;
        }

        FileChooser chooser = new FileChooser();
        chooser.setTitle("Export Benchmark Telemetry CSV");
        chooser.setInitialFileName("mazelab_telemetry_" + System.currentTimeMillis() + ".csv");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV Comma Separated (*.csv)", "*.csv"));
        File defaultDir = SystemFileManager.getDefaultDataDirectory();
        if (defaultDir.exists()) {
            chooser.setInitialDirectory(defaultDir);
        }

        javafx.stage.Window window = (btnExportCsv != null && btnExportCsv.getScene() != null)
                ? btnExportCsv.getScene().getWindow() : null;
        File file = chooser.showSaveDialog(window);
        if (file != null) {
            try {
                SystemFileManager.exportBenchmarkCsv(toExport, file);
                updateStatus("CSV TELEMETRY EXPORTED // " + file.getName());
            } catch (Exception ex) {
                updateStatus("CSV EXPORT FAILED: " + ex.getMessage());
            }
        }
    }

    public void onClearLogsClicked() {
        try {
            executionLogDao.clearLogs();
            refreshExecutionLogsTable();
            updateStatus("SQLITE EXECUTION LOGS CLEARED");
        } catch (Exception ex) {
            updateStatus("CLEAR LOGS FAILED: " + ex.getMessage());
        }
    }

    public void refreshSavedMazesTable() {
        if (savedMazesTable == null) return;
        try {
            List<SavedMazeRecord> records = mazeDao.getAllSavedMazes();
            runOnFxThread(() -> savedMazesTable.getItems().setAll(records));
        } catch (Exception ex) {
            System.err.println("Failed to refresh saved mazes: " + ex.getMessage());
        }
    }

    public void refreshExecutionLogsTable() {
        if (executionLogsTable == null) return;
        try {
            List<ExecutionLogRecord> records = executionLogDao.getRecentLogs(100);
            runOnFxThread(() -> executionLogsTable.getItems().setAll(records));
        } catch (Exception ex) {
            System.err.println("Failed to refresh execution logs: " + ex.getMessage());
        }
    }

    private void logExecutionToDb(SearchResult result) {
        if (result == null || currentMaze == null) return;
        try {
            executionLogDao.logExecution(result, currentMaze, currentSeed);
            refreshExecutionLogsTable();
        } catch (Exception ex) {
            System.err.println("Non-blocking DB telemetry error: " + ex.getMessage());
        }
    }

    private void logComparisonResultsToDb(Map<AlgorithmType, SearchResult> results) {
        if (results == null || currentMaze == null) return;
        try {
            for (SearchResult res : results.values()) {
                executionLogDao.logExecution(res, currentMaze, currentSeed);
            }
            refreshExecutionLogsTable();
        } catch (Exception ex) {
            System.err.println("Non-blocking DB telemetry error: " + ex.getMessage());
        }
    }

    private void runOnFxThread(Runnable action) {
        try {
            if (Platform.isFxApplicationThread()) {
                action.run();
            } else {
                Platform.runLater(action);
            }
        } catch (IllegalStateException e) {
            // Toolkit not initialized in headless unit test
            try {
                action.run();
            } catch (Exception ignored) {}
        }
    }

    // --- Action Handlers ---

    public void applyPreset(int rows, int cols) {
        if (rowsField != null) rowsField.setText(String.valueOf(rows));
        if (colsField != null) colsField.setText(String.valueOf(cols));
        onGenerateClicked();
    }

    public void randomizeSeed() {
        long newSeed = Math.abs(rng.nextLong() % 900_000L) + 100_000L;
        if (seedField != null) {
            seedField.setText(String.valueOf(newSeed));
        }
        onGenerateClicked();
    }

    @FXML
    public void onGenerateClicked() {
        String rowsText = rowsField != null ? rowsField.getText() : String.valueOf(DEFAULT_ROWS);
        String colsText = colsField != null ? colsField.getText() : String.valueOf(DEFAULT_COLS);
        String seedText = seedField != null ? seedField.getText() : String.valueOf(DEFAULT_SEED);

        ValidationResult valResult = validateDimensions(rowsText, colsText);
        if (!valResult.valid()) {
            showValidationError(valResult.errorMessage());
            return;
        }

        clearValidationError();
        runGenerationInBackground(valResult.rows(), valResult.cols(), parseSeed(seedText));
    }

    public void runGenerationInBackground(int rows, int cols, long seed) {
        cancelActiveTask();
        invalidatePlaybackState();
        updateStatus(String.format("Generating %d x %d maze (seed %d)...", rows, cols, seed));

        startTask(new MazeGenerationTask(generator, rows, cols, seed), maze -> {
            currentSeed = seed;
            setMaze(maze);
            if (mainTabPane != null && tabMaze != null) {
                mainTabPane.getSelectionModel().select(tabMaze);
            }
            updateStatus(String.format("Maze generated (%d x %d, seed %d)", rows, cols, seed));
        }, "Generation failed");
    }

    /**
     * Synchronous maze generation for initial setup and unit test execution.
     */
    public void generateAndRenderMaze(int rows, int cols, long seed) {
        Maze maze = generator.generate(rows, cols, seed);
        currentSeed = seed;
        setMaze(maze);
        updateStatus(String.format("Maze generated (%d x %d, seed %d)", rows, cols, seed));
    }

    /**
     * Searches the current maze on a worker thread and replays the recorded events.
     */
    @FXML
    public void onSolvePlayClicked() {
        if (activeTask != null) return;
        if (currentMaze == null) {
            showValidationError("No maze generated. Please generate a maze first.");
            return;
        }

        clearValidationError();
        invalidatePlaybackState();
        updateStatus("Searching with " + selectedAlgorithm.getDisplayName() + "...");
        if (mainTabPane != null && tabMaze != null) {
            mainTabPane.getSelectionModel().select(tabMaze);
        }

        startTask(new MazeSolverTask(createSolver(selectedAlgorithm), currentMaze), result -> {
            lastSearchResult = result;
            updateMetrics(result);
            logExecutionToDb(result);

            if (playbackController != null) {
                playbackController.setEvents(result.events());
                playbackController.play();
            }
            showSearchOutcome(result, null);
        }, "Search failed");
    }

    /**
     * Compares all six algorithms on the same immutable maze snapshot.
     */
    @FXML
    public void onCompareAllClicked() {
        if (activeTask != null) return;
        if (currentMaze == null) {
            showValidationError("No maze generated. Please generate a maze first.");
            return;
        }

        clearValidationError();
        onPauseClicked();
        updateStatus("Comparing all six algorithms...");
        ComparisonBenchmarkTask task = new ComparisonBenchmarkTask(
                currentMaze, currentMaze.getStart(), currentMaze.getGoal(), ComparisonBenchmarkTask.ALL_ALGORITHMS);

        startTask(task, results -> {
            lastComparisonResults = results;
            if (comparisonChartView != null) {
                comparisonChartView.updateResults(results);
            }
            if (mainTabPane != null && tabComparison != null) {
                mainTabPane.getSelectionModel().select(tabComparison);
            }

            logComparisonResultsToDb(results);
            updateStatus("Comparison complete");
        }, "Comparison failed");
    }

    private <T> void startTask(Task<T> task, Consumer<T> onSuccess, String errorPrefix) {
        activeTask = task;
        updateTaskControls();
        task.setOnSucceeded(e -> {
            if (task != activeTask) return;
            activeTask = null;
            updateTaskControls();
            onSuccess.accept(task.getValue());
        });
        task.setOnFailed(e -> {
            if (task != activeTask) return;
            activeTask = null;
            updateTaskControls();
            updateStatus(errorPrefix + ": " + task.getException().getMessage());
        });
        Thread worker = new Thread(task, "mazelab-worker");
        worker.setDaemon(true);
        worker.start();
    }

    private void cancelActiveTask() {
        if (activeTask != null) {
            Task<?> task = activeTask;
            activeTask = null;
            task.cancel();
            updateTaskControls();
        }
    }

    public void onResetClicked() {
        if (playbackController != null) {
            playbackController.reset();
        }
        if (lastSearchResult != null && activeTask == null) {
            showSearchOutcome(lastSearchResult, "Replay rewound");
        }
    }

    public void onStepClicked() {
        if (playbackController != null) {
            playbackController.step();
        }
    }

    public void onPlayClicked() {
        if (playbackController != null) {
            playbackController.play();
            if (lastSearchResult != null && activeTask == null) {
                showSearchOutcome(lastSearchResult, null);
            }
        }
    }

    public void onPauseClicked() {
        if (playbackController != null) {
            playbackController.pause();
        }
    }

    /**
     * Switches the active search algorithm and updates the educational overview.
     */
    public void selectAlgorithm(AlgorithmType algorithm) {
        if (activeTask instanceof MazeSolverTask) {
            cancelActiveTask();
        }
        this.selectedAlgorithm = algorithm;
        if (algorithmSelector != null) {
            algorithmSelector.setValue(algorithm);
        }
        updateAlgorithmOverview(algorithm);
        invalidatePlaybackState();
        if (activeTask == null) {
            updateStatus("Selected " + algorithm.getDisplayName() + " \u00b7 Ready to search");
        }
    }

    /**
     * Aborts active playback, clears event queues, resets metrics, and clears canvas overlays.
     */
    public void invalidatePlaybackState() {
        lastSearchResult = null;
        if (playbackController != null) {
            playbackController.setEvents(List.of());
        } else if (mazeCanvas != null) {
            mazeCanvas.clearOverlay();
        }
        resetMetrics();
        updatePlaybackUI();
    }

    private void updateAlgorithmOverview(AlgorithmType algorithm) {
        if (algorithmOverviewTitle == null || algorithmOverviewDesc == null) {
            return;
        }

        switch (algorithm) {
            case BFS -> {
                algorithmOverviewTitle.setText("Breadth-First Search (BFS)");
                algorithmOverviewDesc.setText(
                        "Uses a FIFO queue to explore in order of distance from the start. " +
                        "It finds a shortest path when each move has the same cost."
                );
                if (guaranteeBadge != null) guaranteeBadge.setText("Shortest path guaranteed");
                if (dataStructureBadge != null) dataStructureBadge.setText("STRUCTURE: FIFO QUEUE");
            }
            case DFS -> {
                algorithmOverviewTitle.setText("Depth-First Search (DFS)");
                algorithmOverviewDesc.setText(
                        "Performs deep exploration along each branch before backtracking using a LIFO stack. " +
                        "It can reach the goal quickly, but it may take a longer route."
                );
                if (guaranteeBadge != null) guaranteeBadge.setText("Shortest path not guaranteed");
                if (dataStructureBadge != null) dataStructureBadge.setText("STRUCTURE: LIFO STACK");
            }
            case ASTAR -> {
                algorithmOverviewTitle.setText("A* Search (Manhattan)");
                algorithmOverviewDesc.setText(
                        "Optimal, targeted pathfinding guided by the Manhattan distance heuristic f(n) = g(n) + h(n). " +
                        "It can focus the search and expand fewer cells than BFS."
                );
                if (guaranteeBadge != null) guaranteeBadge.setText("Shortest path guaranteed");
                if (dataStructureBadge != null) dataStructureBadge.setText("STRUCTURE: PRIORITY QUEUE");
            }
            case DIJKSTRA -> {
                algorithmOverviewTitle.setText("Dijkstra (Uniform Cost)");
                algorithmOverviewDesc.setText(
                        "Guarantees shortest paths by evaluating exact path cost f(n) = g(n) with zero heuristic bias. " +
                        "Expands outward in uniform concentric rings, using a Priority Queue."
                );
                if (guaranteeBadge != null) guaranteeBadge.setText("Shortest path guaranteed");
                if (dataStructureBadge != null) dataStructureBadge.setText("STRUCTURE: PRIORITY QUEUE");
            }
            case GREEDY_BEST_FIRST -> {
                algorithmOverviewTitle.setText("Greedy Best-First Search");
                algorithmOverviewDesc.setText(
                        "Expands the cell that appears closest to the goal using f(n) = h(n). " +
                        "Walls can make that estimate misleading and lead to longer routes."
                );
                if (guaranteeBadge != null) guaranteeBadge.setText("Shortest path not guaranteed");
                if (dataStructureBadge != null) dataStructureBadge.setText("STRUCTURE: PRIORITY QUEUE");
            }
            case BIDIRECTIONAL_BFS -> {
                algorithmOverviewTitle.setText("Bidirectional BFS");
                algorithmOverviewDesc.setText(
                        "Searches from Start and Goal until their visited cells intersect. " +
                        "On some layouts this reduces the number of cells explored."
                );
                if (guaranteeBadge != null) guaranteeBadge.setText("Shortest path guaranteed");
                if (dataStructureBadge != null) dataStructureBadge.setText("STRUCTURE: DUAL QUEUES");
            }
        }
    }

    private static String searchOutcome(SearchResult result) {
        return result.pathFound() ? "Solved" : "No path";
    }

    private void showSearchOutcome(SearchResult result, String replayStatus) {
        String text = String.format("%s \u00b7 %s \u00b7 %.2f ms", searchOutcome(result),
                result.algorithm().getDisplayName(), result.getDurationMillis());
        updateStatus(replayStatus == null ? text : text + " \u00b7 " + replayStatus);
    }

    public void updateMetrics(SearchResult result) {
        if (result == null) {
            resetMetrics();
            return;
        }

        if (metricStatus != null) {
            metricStatus.setText(searchOutcome(result));
            metricStatus.getStyleClass().removeAll("metric-val-green", "metric-val-orange");
            metricStatus.getStyleClass().add(result.pathFound() ? "metric-val-green" : "metric-val-orange");
        }
        if (metricDuration != null) {
            metricDuration.setText(String.format("%.2f ms", result.getDurationMillis()));
        }
        if (metricExplored != null) {
            metricExplored.setText(String.valueOf(result.exploredCount()));
        }
        if (metricFrontier != null) {
            metricFrontier.setText(String.valueOf(result.frontierCount()));
        }
        if (metricPathLength != null) {
            metricPathLength.setText(result.pathFound() ? String.valueOf(result.getPathLength()) : "\u2014");
        }
    }

    public void resetMetrics() {
        if (metricStatus != null) {
            metricStatus.setText("Ready");
            metricStatus.getStyleClass().removeAll("metric-val-green", "metric-val-orange");
        }
        if (metricDuration != null) metricDuration.setText("0.00 ms");
        if (metricExplored != null) metricExplored.setText("0");
        if (metricFrontier != null) metricFrontier.setText("0");
        if (metricPathLength != null) metricPathLength.setText("0");
    }

    private void updatePlaybackUI() {
        if (playbackController == null) {
            return;
        }

        PlaybackController.PlaybackState state = playbackController.getState();
        int total = playbackController.getTotalSteps();
        int step = playbackController.getCurrentStep();

        if (btnPlay != null) {
            String label = switch (state) {
                case PLAYING -> "Pause";
                case COMPLETED -> "Replay";
                default -> "Play";
            };
            btnPlay.setText(label);
            btnPlay.setDisable(total == 0);
        }
        if (btnStep != null) {
            btnStep.setDisable(total == 0 || step >= total);
        }
        if (btnReset != null) {
            btnReset.setDisable(step == 0 && state != PlaybackController.PlaybackState.PLAYING);
        }
        if (timelineSlider != null) {
            timelineSlider.setDisable(total == 0);
        }
    }

    private void updateStepProgressUI(int currentStep) {
        int total = (playbackController != null) ? playbackController.getTotalSteps() : 0;
        if (scrubberLabel != null) {
            scrubberLabel.setText(String.format("%d / %d", currentStep, total));
        }
        if (timelineSlider != null) {
            updatingTimeline = true;
            timelineSlider.setMax(total);
            if (!timelineSlider.isValueChanging()) {
                timelineSlider.setValue(currentStep);
            }
            updatingTimeline = false;
        }
        updatePlaybackUI();
    }

    private void updateTaskControls() {
        boolean busy = activeTask != null;
        if (btnSolvePlay != null) btnSolvePlay.setDisable(busy || currentMaze == null);
        if (btnCompareAll != null) btnCompareAll.setDisable(busy || currentMaze == null);
        if (btnGenerate != null) btnGenerate.setDisable(activeTask instanceof MazeGenerationTask);
        if (taskProgressBar != null) {
            taskProgressBar.setVisible(busy);
            taskProgressBar.setManaged(busy);
            taskProgressBar.setProgress(busy ? -1 : 0);
        }
    }

    private void showValidationError(String message) {
        if (validationErrorLabel != null) {
            validationErrorLabel.setText(message);
            validationErrorLabel.setVisible(true);
            validationErrorLabel.setManaged(true);
        }
        updateStatus("VALIDATION ERROR: " + message);
    }

    private void clearValidationError() {
        if (validationErrorLabel != null) {
            validationErrorLabel.setText("");
            validationErrorLabel.setVisible(false);
            validationErrorLabel.setManaged(false);
        }
    }

    private void updateStatus(String text) {
        if (statusLabel != null) {
            statusLabel.setText(text);
        }
    }

    /**
     * Executes the currently selected algorithm synchronously on the current maze.
     * Used for headless testing and verification.
     */
    public SearchResult solveCurrentMaze() {
        if (currentMaze == null) {
            throw new IllegalStateException("Cannot solve: no maze has been generated");
        }
        MazeSolver solver = createSolver(selectedAlgorithm);
        SearchResult result = solver.solve(currentMaze);
        this.lastSearchResult = result;
        updateMetrics(result);
        logExecutionToDb(result);

        if (mazeCanvas != null && result.pathFound() && result.path() != null) {
            mazeCanvas.clearOverlay();
            mazeCanvas.markExplored(result.events().stream()
                    .filter(e -> e.type() == com.mazelab.event.EventType.CELL_EXPLORED)
                    .map(com.mazelab.event.SearchEvent::position)
                    .toList());
            mazeCanvas.drawPath(result.path());
        }

        if (playbackController != null) {
            playbackController.setEvents(result.events());
        }

        return result;
    }

    /**
     * Factory method creating a MazeSolver for the given algorithm type.
     */
    public static MazeSolver createSolver(AlgorithmType type) {
        return switch (type) {
            case BFS -> new BreadthFirstSearch();
            case DFS -> new DepthFirstSearch();
            case ASTAR -> new AStarSearch();
            case DIJKSTRA -> new DijkstraSearch();
            case GREEDY_BEST_FIRST -> new GreedyBestFirstSearch();
            case BIDIRECTIONAL_BFS -> new BidirectionalBfs();
        };
    }

    // --- Static Validation & Parsing Logic (Headless-Testable) ---

    public record ValidationResult(boolean valid, int rows, int cols, String errorMessage) {
        public static ValidationResult success(int rows, int cols) {
            return new ValidationResult(true, rows, cols, null);
        }

        public static ValidationResult failure(String errorMessage) {
            return new ValidationResult(false, 0, 0, errorMessage);
        }
    }

    public static ValidationResult validateDimensions(String rowsStr, String colsStr) {
        if (rowsStr == null || rowsStr.trim().isEmpty() || colsStr == null || colsStr.trim().isEmpty()) {
            return ValidationResult.failure("Row and column dimensions are required.");
        }

        int r, c;
        try {
            r = Integer.parseInt(rowsStr.trim());
            c = Integer.parseInt(colsStr.trim());
        } catch (NumberFormatException e) {
            return ValidationResult.failure("Dimensions must be valid integers.");
        }

        if (r < MIN_ALLOWED_DIMENSION || c < MIN_ALLOWED_DIMENSION) {
            return ValidationResult.failure(
                    String.format("Dimensions must be at least %dx%d, got %dx%d.",
                            MIN_ALLOWED_DIMENSION, MIN_ALLOWED_DIMENSION, r, c)
            );
        }

        if (r > MAX_ALLOWED_DIMENSION || c > MAX_ALLOWED_DIMENSION) {
            return ValidationResult.failure(
                    String.format("Dimensions cannot exceed %dx%d, got %dx%d.",
                            MAX_ALLOWED_DIMENSION, MAX_ALLOWED_DIMENSION, r, c)
            );
        }

        if (r % 2 == 0 || c % 2 == 0) {
            return ValidationResult.failure("Dimensions must be odd numbers (e.g., 15, 31, 51).");
        }

        return ValidationResult.success(r, c);
    }

    public static long parseSeed(String seedText) {
        if (seedText == null || seedText.trim().isEmpty()) {
            return DEFAULT_SEED;
        }

        String trimmed = seedText.trim();
        try {
            return Long.parseLong(trimmed);
        } catch (NumberFormatException e) {
            long hash = 0xcbf29ce484222325L;
            for (int i = 0; i < trimmed.length(); i++) {
                hash ^= trimmed.charAt(i);
                hash *= 0x100000001b3L;
            }
            return hash;
        }
    }

    // --- Getters / Setters for Testing & Integration ---

    public Maze getCurrentMaze() {
        return currentMaze;
    }

    public AlgorithmType getSelectedAlgorithm() {
        return selectedAlgorithm;
    }

    public long getCurrentSeed() {
        return currentSeed;
    }

    public MazeCanvas getMazeCanvas() {
        return mazeCanvas;
    }

    public void setMazeCanvas(MazeCanvas mazeCanvas) {
        this.mazeCanvas = mazeCanvas;
    }

    public PlaybackController getPlaybackController() {
        return playbackController;
    }

    public ComparisonChartView getComparisonChartView() {
        return comparisonChartView;
    }

    public SearchResult getLastSearchResult() {
        return lastSearchResult;
    }

    public void setGenerator(MazeGenerator generator) {
        if (generator != null) {
            this.generator = generator;
        }
    }

    public void setPlaybackController(PlaybackController playbackController) {
        this.playbackController = playbackController;
    }

    public void setComparisonChartView(ComparisonChartView comparisonChartView) {
        this.comparisonChartView = comparisonChartView;
    }

    public MazeDao getMazeDao() {
        return mazeDao;
    }

    public void setMazeDao(MazeDao mazeDao) {
        if (mazeDao != null) {
            this.mazeDao = mazeDao;
        }
    }

    public ExecutionLogDao getExecutionLogDao() {
        return executionLogDao;
    }

    public void setExecutionLogDao(ExecutionLogDao executionLogDao) {
        if (executionLogDao != null) {
            this.executionLogDao = executionLogDao;
        }
    }

    public TableView<SavedMazeRecord> getSavedMazesTable() {
        return savedMazesTable;
    }

    public TableView<ExecutionLogRecord> getExecutionLogsTable() {
        return executionLogsTable;
    }

    public Map<AlgorithmType, SearchResult> getLastComparisonResults() {
        return lastComparisonResults;
    }
}
