package com.mazelab.service;

import com.mazelab.generator.MazeGenerator;
import com.mazelab.model.Maze;
import javafx.concurrent.Task;

import java.util.Objects;

/**
 * Non-blocking JavaFX Task for asynchronous maze generation off the UI thread.
 */
public class MazeGenerationTask extends Task<Maze> {

    private final MazeGenerator generator;
    private final int rows;
    private final int cols;
    private final long seed;

    /**
     * Constructs a MazeGenerationTask with the specified generator parameters.
     *
     * @param generator maze generator implementation
     * @param rows      grid row count
     * @param cols      grid column count
     * @param seed      random number generator seed
     */
    public MazeGenerationTask(MazeGenerator generator, int rows, int cols, long seed) {
        this.generator = Objects.requireNonNull(generator, "Generator cannot be null");
        if (rows < 5 || cols < 5) {
            throw new IllegalArgumentException(String.format("Dimensions must be >= 5, got %dx%d", rows, cols));
        }
        this.rows = rows;
        this.cols = cols;
        this.seed = seed;
    }

    @Override
    protected Maze call() throws Exception {
        updateTitle("Maze Generation");
        updateMessage(String.format("Generating %dx%d maze (Seed: %d)...", rows, cols, seed));
        updateProgress(-1, 1);

        Maze maze = generator.generate(rows, cols, seed);

        updateProgress(1, 1);
        updateMessage(String.format("Generated %dx%d maze successfully", rows, cols));
        return maze;
    }

    public int getRows() {
        return rows;
    }

    public int getCols() {
        return cols;
    }

    public long getSeed() {
        return seed;
    }
}
