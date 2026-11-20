package com.mazelab.service;

import com.mazelab.JavaFxTestSupport;
import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.DepthFirstSearch;
import com.mazelab.solver.SearchResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Background Concurrency Tasks (MazeGenerationTask, MazeSolverTask, ComparisonBenchmarkTask)")
class BackgroundTasksTest {

    @BeforeAll
    static void initJavaFx() {
        JavaFxTestSupport.ensurePlatformInitialized();
    }

    @Nested
    @DisplayName("MazeGenerationTask Tests")
    class MazeGenerationTaskTests {

        @Test
        @DisplayName("Executes generation in background thread and produces valid maze")
        void executesGenerationInBackground() throws Exception {
            RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
            MazeGenerationTask task = new MazeGenerationTask(generator, 21, 21, 12345L);

            CompletableFuture<Maze> future = new CompletableFuture<>();
            task.setOnSucceeded(e -> future.complete(task.getValue()));
            task.setOnFailed(e -> future.completeExceptionally(task.getException()));

            Thread worker = new Thread(task);
            worker.start();

            Maze maze = future.get(5, TimeUnit.SECONDS);
            assertNotNull(maze);
            assertEquals(21, maze.getRows());
            assertEquals(21, maze.getCols());
            assertTrue(maze.isOpen(maze.getStart()));
            assertTrue(maze.isOpen(maze.getGoal()));
        }

        @Test
        @DisplayName("Seeded generation produces identical results across tasks")
        void seededGenerationDeterministic() throws Exception {
            RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
            MazeGenerationTask task1 = new MazeGenerationTask(generator, 15, 15, 42L);
            MazeGenerationTask task2 = new MazeGenerationTask(generator, 15, 15, 42L);

            CompletableFuture<Maze> f1 = new CompletableFuture<>();
            task1.setOnSucceeded(e -> f1.complete(task1.getValue()));
            new Thread(task1).start();

            CompletableFuture<Maze> f2 = new CompletableFuture<>();
            task2.setOnSucceeded(e -> f2.complete(task2.getValue()));
            new Thread(task2).start();

            Maze m1 = f1.get(5, TimeUnit.SECONDS);
            Maze m2 = f2.get(5, TimeUnit.SECONDS);

            for (int r = 0; r < 15; r++) {
                for (int c = 0; c < 15; c++) {
                    assertEquals(m1.getCellType(r, c), m2.getCellType(r, c));
                }
            }
        }

        @Test
        @DisplayName("Invalid dimensions or null generator throw exceptions")
        void invalidInputsThrowExceptions() {
            RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
            assertThrows(NullPointerException.class, () -> new MazeGenerationTask(null, 15, 15, 42L));
            assertThrows(IllegalArgumentException.class, () -> new MazeGenerationTask(generator, 4, 15, 42L));
            assertThrows(IllegalArgumentException.class, () -> new MazeGenerationTask(generator, 15, 3, 42L));
        }
    }

    @Nested
    @DisplayName("MazeSolverTask Tests")
    class MazeSolverTaskTests {

        @Test
        @DisplayName("Executes BFS, DFS, and A* in background thread successfully")
        void executesSolversInBackground() throws Exception {
            Maze maze = new RandomizedDfsGenerator().generate(19, 19, 999L);

            // 1. BFS Task
            MazeSolverTask bfsTask = new MazeSolverTask(new BreadthFirstSearch(), maze);
            CompletableFuture<SearchResult> bfsFuture = new CompletableFuture<>();
            bfsTask.setOnSucceeded(e -> bfsFuture.complete(bfsTask.getValue()));
            new Thread(bfsTask).start();
            SearchResult bfsResult = bfsFuture.get(5, TimeUnit.SECONDS);
            assertNotNull(bfsResult);
            assertTrue(bfsResult.pathFound());
            assertEquals(AlgorithmType.BFS, bfsResult.algorithm());

            // 2. DFS Task
            MazeSolverTask dfsTask = new MazeSolverTask(new DepthFirstSearch(), maze);
            CompletableFuture<SearchResult> dfsFuture = new CompletableFuture<>();
            dfsTask.setOnSucceeded(e -> dfsFuture.complete(dfsTask.getValue()));
            new Thread(dfsTask).start();
            SearchResult dfsResult = dfsFuture.get(5, TimeUnit.SECONDS);
            assertNotNull(dfsResult);
            assertTrue(dfsResult.pathFound());
            assertEquals(AlgorithmType.DFS, dfsResult.algorithm());

            // 3. A* Task
            MazeSolverTask astarTask = new MazeSolverTask(new AStarSearch(), maze);
            CompletableFuture<SearchResult> astarFuture = new CompletableFuture<>();
            astarTask.setOnSucceeded(e -> astarFuture.complete(astarTask.getValue()));
            new Thread(astarTask).start();
            SearchResult astarResult = astarFuture.get(5, TimeUnit.SECONDS);
            assertNotNull(astarResult);
            assertTrue(astarResult.pathFound());
            assertEquals(AlgorithmType.ASTAR, astarResult.algorithm());

            // Optimal path equality between BFS and A*
            assertEquals(bfsResult.getPathLength(), astarResult.getPathLength(),
                    "BFS and A* must discover identical shortest path length");
        }

        @Test
        @DisplayName("MazeSolverTask supports custom start and goal positions")
        void solverWithCustomEndpoints() throws Exception {
            Maze maze = new RandomizedDfsGenerator().generate(15, 15, 100L);
            Position customStart = new Position(1, 1);
            Position customGoal = new Position(1, 3); // immediate corridor neighbor
            assertTrue(maze.isOpen(customStart));

            MazeSolverTask task = new MazeSolverTask(new BreadthFirstSearch(), maze, customStart, customGoal);
            CompletableFuture<SearchResult> future = new CompletableFuture<>();
            task.setOnSucceeded(e -> future.complete(task.getValue()));
            new Thread(task).start();

            SearchResult result = future.get(5, TimeUnit.SECONDS);
            assertNotNull(result);
        }

        @Test
        @DisplayName("Null parameters in MazeSolverTask throw NullPointerException")
        void nullParametersThrow() {
            Maze maze = new RandomizedDfsGenerator().generate(15, 15, 100L);
            assertThrows(NullPointerException.class, () -> new MazeSolverTask(null, maze));
            assertThrows(NullPointerException.class, () -> new MazeSolverTask(new BreadthFirstSearch(), null));
        }
    }

    @Nested
    @DisplayName("ComparisonBenchmarkTask Tests")
    class ComparisonBenchmarkTaskTests {

        @Test
        @DisplayName("Runs BFS, DFS, and A* on identical maze and returns ordered map")
        void comparisonBenchmarkRunsAllAlgorithms() throws Exception {
            Maze maze = new RandomizedDfsGenerator().generate(25, 25, 777L);
            ComparisonBenchmarkTask task = new ComparisonBenchmarkTask(maze);

            CompletableFuture<Map<AlgorithmType, SearchResult>> future = new CompletableFuture<>();
            task.setOnSucceeded(e -> future.complete(task.getValue()));
            task.setOnFailed(e -> future.completeExceptionally(task.getException()));

            new Thread(task).start();

            Map<AlgorithmType, SearchResult> results = future.get(10, TimeUnit.SECONDS);
            assertNotNull(results);
            assertEquals(3, results.size());

            assertTrue(results.containsKey(AlgorithmType.BFS));
            assertTrue(results.containsKey(AlgorithmType.DFS));
            assertTrue(results.containsKey(AlgorithmType.ASTAR));

            SearchResult bfs = results.get(AlgorithmType.BFS);
            SearchResult dfs = results.get(AlgorithmType.DFS);
            SearchResult astar = results.get(AlgorithmType.ASTAR);

            assertTrue(bfs.pathFound());
            assertTrue(dfs.pathFound());
            assertTrue(astar.pathFound());

            // Shortest path guarantee between BFS and A*
            assertEquals(bfs.getPathLength(), astar.getPathLength(),
                    "BFS and A* must agree on shortest path length in benchmark");

            // Valid path for DFS
            assertTrue(dfs.getPathLength() >= bfs.getPathLength(),
                    "DFS path length must be >= shortest path");
        }

        @Test
        @DisplayName("Null maze throws NullPointerException")
        void nullMazeThrows() {
            assertThrows(NullPointerException.class, () -> new ComparisonBenchmarkTask(null));
        }
    }
}
