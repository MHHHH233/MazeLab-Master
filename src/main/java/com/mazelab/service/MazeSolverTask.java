package com.mazelab.service;

import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.MazeSolver;
import com.mazelab.solver.SearchResult;
import javafx.concurrent.Task;

import java.util.Objects;

/**
 * Non-blocking JavaFX Task for asynchronous pathfinding algorithm execution off the UI thread.
 */
public class MazeSolverTask extends Task<SearchResult> {

    private final MazeSolver solver;
    private final Maze maze;
    private final Position customStart;
    private final Position customGoal;

    /**
     * Constructs a MazeSolverTask using the default maze start and goal.
     *
     * @param solver the pathfinding solver to execute
     * @param maze   the maze snapshot to solve
     */
    public MazeSolverTask(MazeSolver solver, Maze maze) {
        this(solver, maze, null, null);
    }

    /**
     * Constructs a MazeSolverTask using explicit custom start and goal positions.
     *
     * @param solver      the pathfinding solver to execute
     * @param maze        the maze snapshot to solve
     * @param customStart custom start position (or null to use maze default)
     * @param customGoal  custom goal position (or null to use maze default)
     */
    public MazeSolverTask(MazeSolver solver, Maze maze, Position customStart, Position customGoal) {
        this.solver = Objects.requireNonNull(solver, "Solver cannot be null");
        this.maze = Objects.requireNonNull(maze, "Maze cannot be null");
        this.customStart = customStart;
        this.customGoal = customGoal;
    }

    @Override
    protected SearchResult call() throws Exception {
        String algoName = solver.getAlgorithmType().getDisplayName();
        updateTitle(algoName + " Solver");
        updateMessage(String.format("Solving with %s on %dx%d grid...", algoName, maze.getRows(), maze.getCols()));
        updateProgress(-1, 1);

        SearchResult result;
        if (customStart != null && customGoal != null) {
            result = solver.solve(maze, customStart, customGoal);
        } else {
            result = solver.solve(maze);
        }

        updateProgress(1, 1);
        updateMessage(String.format("%s finished in %.2f ms (Explored: %d, Path: %d)",
                algoName, result.getDurationMillis(), result.exploredCount(), result.getPathLength()));
        return result;
    }

    public MazeSolver getSolver() {
        return solver;
    }

    public Maze getMaze() {
        return maze;
    }
}
