package com.mazelab.solver;

import com.mazelab.event.SearchEvent;
import com.mazelab.model.Direction;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * Greedy Best-First Search pathfinding solver.
 *
 * Evaluation function: f(n) = h(n).
 * Aggressively expands nodes estimated to be closest to the target.
 * Extremely fast in open or convex spaces, but vulnerable to local minima/traps
 * and does not guarantee shortest path optimality.
 */
public class GreedyBestFirstSearch implements MazeSolver {

    private final HeuristicType heuristic;

    public GreedyBestFirstSearch() {
        this(HeuristicType.MANHATTAN);
    }

    public GreedyBestFirstSearch(HeuristicType heuristic) {
        this.heuristic = Objects.requireNonNull(heuristic, "Heuristic cannot be null");
    }

    private record Node(Position pos, double h, long sequence) implements Comparable<Node> {
        @Override
        public int compareTo(Node other) {
            int cmp = Double.compare(this.h, other.h);
            if (cmp != 0) {
                return cmp;
            }
            return Long.compare(this.sequence, other.sequence);
        }
    }

    @Override
    public AlgorithmType getAlgorithmType() {
        return AlgorithmType.GREEDY_BEST_FIRST;
    }

    @Override
    public SearchResult solve(Maze maze, Position customStart, Position customGoal) {
        validateInputs(maze, customStart, customGoal);

        long t0 = System.nanoTime();
        long stepIndex = 0;
        List<SearchEvent> events = new ArrayList<>();

        int rows = maze.getRows();
        int cols = maze.getCols();

        if (!maze.isOpen(customStart)) {
            long durationNanos = Math.max(1L, System.nanoTime() - t0);
            return new SearchResult(AlgorithmType.GREEDY_BEST_FIRST, false, List.of(), 0, 0, durationNanos, events);
        }

        if (customStart.equals(customGoal)) {
            List<Position> path = List.of(customStart);
            events.add(SearchEvent.frontierAdded(stepIndex++, customStart));
            events.add(SearchEvent.cellExplored(stepIndex++, customStart));
            events.add(SearchEvent.pathFound(stepIndex, customStart, path));
            long durationNanos = Math.max(1L, System.nanoTime() - t0);
            return new SearchResult(AlgorithmType.GREEDY_BEST_FIRST, true, path, 1, 1, durationNanos, events);
        }

        boolean[][] visited = new boolean[rows][cols];
        Position[][] parent = new Position[rows][cols];

        PriorityQueue<Node> pq = new PriorityQueue<>();
        long seqCounter = 0;

        double startH = heuristic.calculate(customStart, customGoal);
        pq.add(new Node(customStart, startH, seqCounter++));
        visited[customStart.row()][customStart.col()] = true;
        events.add(SearchEvent.frontierAdded(stepIndex++, customStart));

        int exploredCount = 0;
        int frontierCount = 1;
        boolean found = false;

        while (!pq.isEmpty()) {
            Node curr = pq.poll();
            Position u = curr.pos();

            exploredCount++;
            events.add(SearchEvent.cellExplored(stepIndex++, u));

            if (u.equals(customGoal)) {
                found = true;
                break;
            }

            for (Direction dir : Direction.values()) {
                int nr = u.row() + dir.getDeltaRow();
                int nc = u.col() + dir.getDeltaCol();

                if (maze.isOpen(nr, nc) && !visited[nr][nc]) {
                    visited[nr][nc] = true;
                    Position next = new Position(nr, nc);
                    parent[nr][nc] = u;
                    double h = heuristic.calculate(next, customGoal);
                    pq.add(new Node(next, h, seqCounter++));
                    frontierCount++;
                    events.add(SearchEvent.frontierAdded(stepIndex++, next));
                }
            }
        }

        List<Position> path = List.of();
        if (found) {
            path = reconstructPath(parent, customStart, customGoal);
            events.add(SearchEvent.pathFound(stepIndex, customGoal, path));
        }

        long durationNanos = Math.max(1L, System.nanoTime() - t0);
        return new SearchResult(AlgorithmType.GREEDY_BEST_FIRST, found, path, exploredCount, frontierCount, durationNanos, events);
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

    private void validateInputs(Maze maze, Position start, Position goal) {
        Objects.requireNonNull(maze, "Maze cannot be null");
        Objects.requireNonNull(start, "Start position cannot be null");
        Objects.requireNonNull(goal, "Goal position cannot be null");
        if (!maze.isInBounds(start)) {
            throw new IllegalArgumentException("Start position out of bounds: " + start);
        }
        if (!maze.isInBounds(goal)) {
            throw new IllegalArgumentException("Goal position out of bounds: " + goal);
        }
    }
}
