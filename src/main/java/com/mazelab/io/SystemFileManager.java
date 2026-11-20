package com.mazelab.io;

import com.mazelab.model.Maze;
import com.mazelab.model.MazeSerialization;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.SearchResult;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.Objects;

/**
 * File System manager for loading/saving mazes, exporting telemetry CSVs,
 * and capturing canvas images to local disk.
 */
public final class SystemFileManager {

    public static final String DEFAULT_DATA_DIR = "data";
    public static final String DEFAULT_MAZES_DIR = "data/mazes";

    private SystemFileManager() {}

    public static File getDefaultDataDirectory() {
        File dir = new File(DEFAULT_DATA_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    public static File getDefaultMazesDirectory() {
        File dir = new File(DEFAULT_MAZES_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
        return dir;
    }

    /**
     * Saves a Maze to disk in ASCII format.
     */
    public static void saveMazeToFile(Maze maze, File file) throws IOException {
        Objects.requireNonNull(maze, "Maze cannot be null");
        Objects.requireNonNull(file, "File cannot be null");

        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        String ascii = MazeSerialization.toAscii(maze);
        Files.writeString(file.toPath(), ascii, StandardCharsets.UTF_8);
    }

    /**
     * Loads a Maze from a text file on disk.
     */
    public static Maze loadMazeFromFile(File file) throws IOException {
        Objects.requireNonNull(file, "File cannot be null");
        if (!file.exists() || !file.isFile()) {
            throw new IllegalArgumentException("File does not exist or is not a regular file: " + file.getAbsolutePath());
        }

        String content = Files.readString(file.toPath(), StandardCharsets.UTF_8);
        return MazeSerialization.fromAscii(content);
    }

    /**
     * Exports a comparative benchmark result map to a standard CSV file.
     */
    public static void exportBenchmarkCsv(Map<AlgorithmType, SearchResult> results, File file) throws IOException {
        Objects.requireNonNull(results, "Results cannot be null");
        Objects.requireNonNull(file, "File cannot be null");

        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Algorithm,Path_Found,Explored_Nodes,Frontier_Nodes,Path_Length,Execution_Duration_Ms\n");

        for (Map.Entry<AlgorithmType, SearchResult> entry : results.entrySet()) {
            SearchResult res = entry.getValue();
            sb.append(entry.getKey().name()).append(",")
              .append(res.pathFound()).append(",")
              .append(res.exploredCount()).append(",")
              .append(res.frontierCount()).append(",")
              .append(res.getPathLength()).append(",")
              .append(String.format(java.util.Locale.US, "%.4f", res.getDurationMillis())).append("\n");
        }

        Files.writeString(file.toPath(), sb.toString(), StandardCharsets.UTF_8);
    }

    /**
     * Captures a high-resolution snapshot of the JavaFX Canvas and saves it as a PNG file.
     */
    public static void exportCanvasToPng(Canvas canvas, File file) throws IOException {
        Objects.requireNonNull(canvas, "Canvas cannot be null");
        Objects.requireNonNull(file, "File cannot be null");

        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }

        SnapshotParameters params = new SnapshotParameters();
        params.setFill(Color.web("#04070a")); // Abyss background

        WritableImage snapshot = canvas.snapshot(params, null);
        BufferedImage bufferedImage = SwingFXUtils.fromFXImage(snapshot, null);

        boolean ok = ImageIO.write(bufferedImage, "png", file);
        if (!ok) {
            throw new IOException("No appropriate image writer found for PNG format");
        }
    }
}
