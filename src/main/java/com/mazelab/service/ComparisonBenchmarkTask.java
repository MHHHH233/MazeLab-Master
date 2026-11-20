package com.mazelab.service;

import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.BidirectionalBfs;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.DepthFirstSearch;
import com.mazelab.solver.DijkstraSearch;
import com.mazelab.solver.GreedyBestFirstSearch;
import com.mazelab.solver.MazeSolver;
import com.mazelab.solver.SearchResult;
import javafx.concurrent.Task;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Non-blocking JavaFX Task that executes BFS, DFS, and A* against the identical maze snapshot
 * in the background for fair, reproducible algorithmic comparison.
 */
public class ComparisonBenchmarkTask extends Task<Map<AlgorithmType, SearchResult>> {

    public static final List<AlgorithmType> DEFAULT_ALGORITHMS = List.of(
            AlgorithmType.BFS,
            AlgorithmType.DFS,
            AlgorithmType.ASTAR
    );

    public static final List<AlgorithmType> ALL_ALGORITHMS = List.of(
            AlgorithmType.BFS,
            AlgorithmType.DFS,
            AlgorithmType.ASTAR,
            AlgorithmType.DIJKSTRA,
            AlgorithmType.GREEDY_BEST_FIRST,
            AlgorithmType.BIDIRECTIONAL_BFS
    );

    private final Maze maze;
    private final Position customStart;
    private final Position customGoal;
    private final List<AlgorithmType> algorithms;

    /**
     * Constructs a ComparisonBenchmarkTask using the default maze start and goal.
     *
     * @param maze the maze snapshot to evaluate
     */
    public ComparisonBenchmarkTask(Maze maze) {
        this(maze, null, null, DEFAULT_ALGORITHMS);
    }

    /**
     * Constructs a ComparisonBenchmarkTask using explicit custom start and goal positions.
     *
     * @param maze        the maze snapshot to evaluate
     * @param customStart custom start position
     * @param customGoal  custom goal position
     */
    public ComparisonBenchmarkTask(Maze maze, Position customStart, Position customGoal) {
        this(maze, customStart, customGoal, DEFAULT_ALGORITHMS);
    }

    /**
     * Constructs a ComparisonBenchmarkTask with custom algorithms list.
     */
    public ComparisonBenchmarkTask(Maze maze, Position customStart, Position customGoal, List<AlgorithmType> algorithms) {
        this.maze = Objects.requireNonNull(maze, "Maze cannot be null");
        this.customStart = customStart;
        this.customGoal = customGoal;
        this.algorithms = (algorithms != null && !algorithms.isEmpty()) ? List.copyOf(algorithms) : DEFAULT_ALGORITHMS;
    }

    @Override
    protected Map<AlgorithmType, SearchResult> call() throws Exception {
        updateTitle("Comparison Benchmark");
        updateMessage("Preparing comparison benchmark...");
        int total = algorithms.size();
        updateProgress(0, total);

        Map<AlgorithmType, SearchResult> results = new LinkedHashMap<>();
        int count = 0;

        for (AlgorithmType type : algorithms) {
            updateMessage("Executing " + type.getDisplayName() + "...");
            MazeSolver solver = createSolverForBenchmark(type);
            SearchResult result = solveWith(solver);
            results.put(type, result);
            count++;
            updateProgress(count, total);
        }

        updateMessage("Comparison benchmark complete across " + total + " algorithms");
        return Collections.unmodifiableMap(results);
    }

    private static MazeSolver createSolverForBenchmark(AlgorithmType type) {
        return switch (type) {
            case BFS -> new BreadthFirstSearch();
            case DFS -> new DepthFirstSearch();
            case ASTAR -> new AStarSearch();
            case DIJKSTRA -> new DijkstraSearch();
            case GREEDY_BEST_FIRST -> new GreedyBestFirstSearch();
            case BIDIRECTIONAL_BFS -> new BidirectionalBfs();
        };
    }

    private SearchResult solveWith(MazeSolver solver) {
        if (customStart != null && customGoal != null) {
            return solver.solve(maze, customStart, customGoal);
        }
        return solver.solve(maze);
    }

    public Maze getMaze() {
        return maze;
    }
}
