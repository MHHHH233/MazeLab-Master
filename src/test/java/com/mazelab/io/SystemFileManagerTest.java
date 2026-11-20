package com.mazelab.io;

import com.mazelab.JavaFxTestSupport;
import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.model.Maze;
import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.SearchResult;
import com.mazelab.view.MazeCanvas;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("System File Manager & I/O Tests")
class SystemFileManagerTest {

    @BeforeAll
    static void initJavaFx() {
        JavaFxTestSupport.ensurePlatformInitialized();
    }

    @Test
    @DisplayName("Default directories exist or can be created")
    void defaultDirectories() {
        File dataDir = SystemFileManager.getDefaultDataDirectory();
        assertNotNull(dataDir);
        assertTrue(dataDir.exists());

        File mazesDir = SystemFileManager.getDefaultMazesDirectory();
        assertNotNull(mazesDir);
        assertTrue(mazesDir.exists());
    }

    @Test
    @DisplayName("Save and load maze to disk via ASCII format")
    void saveAndLoadMazeRoundTrip(@TempDir Path tempDir) throws IOException {
        RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
        Maze original = generator.generate(21, 21, 12345L);

        File mazeFile = tempDir.resolve("test_maze.maze").toFile();
        SystemFileManager.saveMazeToFile(original, mazeFile);

        assertTrue(mazeFile.exists());
        assertTrue(mazeFile.length() > 0);

        Maze loaded = SystemFileManager.loadMazeFromFile(mazeFile);
        assertNotNull(loaded);
        assertEquals(original.getRows(), loaded.getRows());
        assertEquals(original.getCols(), loaded.getCols());
        assertEquals(original.getStart(), loaded.getStart());
        assertEquals(original.getGoal(), loaded.getGoal());

        for (int r = 0; r < original.getRows(); r++) {
            for (int c = 0; c < original.getCols(); c++) {
                assertEquals(original.isWall(r, c), loaded.isWall(r, c),
                        "Mismatch at cell (" + r + "," + c + ")");
            }
        }
    }

    @Test
    @DisplayName("Load maze throws on non-existent file")
    void loadNonExistentFileThrows() {
        File nonExistent = new File("non_existent_maze_file_99999.maze");
        assertThrows(IllegalArgumentException.class, () -> SystemFileManager.loadMazeFromFile(nonExistent));
    }

    @Test
    @DisplayName("Export benchmark CSV generates valid comma-separated format")
    void exportBenchmarkCsvGeneratesValidFormat(@TempDir Path tempDir) throws IOException {
        RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
        Maze maze = generator.generate(15, 15, 42L);

        BreadthFirstSearch bfs = new BreadthFirstSearch();
        AStarSearch astar = new AStarSearch();

        SearchResult bfsRes = bfs.solve(maze);
        SearchResult astarRes = astar.solve(maze);

        Map<AlgorithmType, SearchResult> results = new LinkedHashMap<>();
        results.put(AlgorithmType.BFS, bfsRes);
        results.put(AlgorithmType.ASTAR, astarRes);

        File csvFile = tempDir.resolve("telemetry_export.csv").toFile();
        SystemFileManager.exportBenchmarkCsv(results, csvFile);

        assertTrue(csvFile.exists());
        List<String> lines = Files.readAllLines(csvFile.toPath());
        assertFalse(lines.isEmpty());

        assertEquals("Algorithm,Path_Found,Explored_Nodes,Frontier_Nodes,Path_Length,Execution_Duration_Ms", lines.get(0));
        assertEquals(3, lines.size(), "Header plus 2 algorithm rows");

        assertTrue(lines.get(1).startsWith("BFS,true,"));
        assertTrue(lines.get(2).startsWith("ASTAR,true,"));
    }

    @Test
    @DisplayName("Export canvas to PNG creates readable image file")
    void exportCanvasToPngCreatesValidImage(@TempDir Path tempDir) throws Exception {
        RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
        Maze maze = generator.generate(15, 15, 42L);

        File pngFile = tempDir.resolve("snapshot.png").toFile();

        java.util.concurrent.CompletableFuture<Void> future = new java.util.concurrent.CompletableFuture<>();
        javafx.application.Platform.runLater(() -> {
            try {
                MazeCanvas canvas = new MazeCanvas(300, 300);
                canvas.renderMaze(maze);
                SystemFileManager.exportCanvasToPng(canvas, pngFile);
                future.complete(null);
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });

        future.get(5, java.util.concurrent.TimeUnit.SECONDS);

        assertTrue(pngFile.exists());
        assertTrue(pngFile.length() > 0);

        BufferedImage img = ImageIO.read(pngFile);
        assertNotNull(img, "Exported file should be a valid readable PNG image");
        assertTrue(img.getWidth() > 0);
        assertTrue(img.getHeight() > 0);
    }
}
