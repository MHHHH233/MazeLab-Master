package com.mazelab.solver;

import com.mazelab.event.SearchEvent;
import com.mazelab.model.Direction;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Depth-First Search (DFS) pathfinding solver.
 * Utilizes an explicit iterative LIFO heap stack (zero JVM call-stack recursion)
 * to traverse deep into corridors before backtracking.
 *
 * Guarantees a valid path of contiguous 4-way legal moves, without claiming optimality.
 */
public class DepthFirstSearch implements MazeSolver {

    @Override
    public AlgorithmType getAlgorithmType() {
        return AlgorithmType.DFS;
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
            return new SearchResult(AlgorithmType.DFS, false, List.of(), 0, 0, durationNanos, events);
        }

        boolean[][] visited = new boolean[rows][cols];
        Position[][] parent = new Position[rows][cols];
        Deque<Position> stack = new ArrayDeque<>();

        int frontierCount = 0;
        int exploredCount = 0;

        // Initialize frontier with start cell
        visited[customStart.row()][customStart.col()] = true;
        stack.push(customStart);
        frontierCount++;
        events.add(SearchEvent.frontierAdded(stepIndex++, customStart));

        boolean found = false;
        List<Position> path = null;
        Direction[] dirs = Direction.values();

        while (!stack.isEmpty()) {
            Position current = stack.pop();
            exploredCount++;
            events.add(SearchEvent.cellExplored(stepIndex++, current));

            if (current.equals(customGoal)) {
                found = true;
                path = reconstructPath(parent, customStart, customGoal);
                events.add(SearchEvent.pathFound(stepIndex++, current, path));
                break;
            }

            // Push in reverse order so the first cardinal direction (UP) is popped first
            for (int i = dirs.length - 1; i >= 0; i--) {
                Direction dir = dirs[i];
                Position next = current.translate(dir.getDeltaRow(), dir.getDeltaCol());
                if (maze.isInBounds(next) && maze.isOpen(next)) {
                    if (!visited[next.row()][next.col()]) {
                        visited[next.row()][next.col()] = true;
                        parent[next.row()][next.col()] = current;
                        stack.push(next);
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
        return new SearchResult(AlgorithmType.DFS, found, path, exploredCount, frontierCount, durationNanos, events);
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
