package com.mazelab.solver;

import com.mazelab.event.SearchEvent;
import com.mazelab.model.Direction;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Queue;

/**
 * Breadth-First Search (BFS) pathfinding solver.
 * Utilizes an iterative FIFO queue to explore the maze radially,
 * guaranteeing the shortest (optimal) path in 4-directional unit-cost grids.
 */
public class BreadthFirstSearch implements MazeSolver {

    @Override
    public AlgorithmType getAlgorithmType() {
        return AlgorithmType.BFS;
    }

    @Override
    public SearchResult solve(Maze maze, Position customStart, Position customGoal) {
        validateInputs(maze, customStart, customGoal);

        long t0 = System.nanoTime();
        long stepIndex = 0;
        List<SearchEvent> events = new ArrayList<>();

        int rows = maze.getRows();
        int cols = maze.getCols();

        // If start cell is not open, search cannot proceed
        if (!maze.isOpen(customStart)) {
            events.add(SearchEvent.noPathFound(stepIndex++));
            long durationNanos = Math.max(1L, System.nanoTime() - t0);
            return new SearchResult(AlgorithmType.BFS, false, List.of(), 0, 0, durationNanos, events);
        }

        boolean[][] visited = new boolean[rows][cols];
        Position[][] parent = new Position[rows][cols];
        Queue<Position> queue = new ArrayDeque<>();

        int frontierCount = 0;
        int exploredCount = 0;

        // Initialize frontier with start cell
        visited[customStart.row()][customStart.col()] = true;
        queue.add(customStart);
        frontierCount++;
        events.add(SearchEvent.frontierAdded(stepIndex++, customStart));

        boolean found = false;
        List<Position> path = null;

        while (!queue.isEmpty()) {
            Position current = queue.poll();
            exploredCount++;
            events.add(SearchEvent.cellExplored(stepIndex++, current));

            if (current.equals(customGoal)) {
                found = true;
                path = reconstructPath(parent, customStart, customGoal);
                events.add(SearchEvent.pathFound(stepIndex++, current, path));
                break;
            }

            for (Direction dir : Direction.values()) {
                Position next = current.translate(dir.getDeltaRow(), dir.getDeltaCol());
                if (maze.isInBounds(next) && maze.isOpen(next)) {
                    if (!visited[next.row()][next.col()]) {
                        visited[next.row()][next.col()] = true;
                        parent[next.row()][next.col()] = current;
                        queue.add(next);
                        frontierCount++;
                        events.add(SearchEvent.frontierAdded(stepIndex++, next));
                    }
                }
            }
        }

        if (!found) {
            events.add(SearchEvent.noPathFound(stepIndex++));
            path = List.of();
        }

        long durationNanos = Math.max(1L, System.nanoTime() - t0);
        return new SearchResult(AlgorithmType.BFS, found, path, exploredCount, frontierCount, durationNanos, events);
    }

    private void validateInputs(Maze maze, Position start, Position goal) {
        if (maze == null) {
            throw new IllegalArgumentException("Maze cannot be null");
        }
        if (start == null) {
            throw new IllegalArgumentException("Start position cannot be null");
        }
        if (goal == null) {
            throw new IllegalArgumentException("Goal position cannot be null");
        }
        if (!maze.isInBounds(start)) {
            throw new IllegalArgumentException("Start position " + start + " is out of maze bounds");
        }
        if (!maze.isInBounds(goal)) {
            throw new IllegalArgumentException("Goal position " + goal + " is out of maze bounds");
        }
    }

    private List<Position> reconstructPath(Position[][] parent, Position start, Position goal) {
        List<Position> path = new ArrayList<>();
        Position curr = goal;
        while (curr != null) {
            path.add(curr);
            if (curr.equals(start)) {
                break;
            }
            curr = parent[curr.row()][curr.col()];
        }
        Collections.reverse(path);
        return Collections.unmodifiableList(path);
    }
}
