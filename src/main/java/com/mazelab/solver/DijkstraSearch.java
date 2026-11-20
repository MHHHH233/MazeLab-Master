package com.mazelab.solver;

import com.mazelab.event.SearchEvent;
import com.mazelab.model.Direction;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;

/**
 * Dijkstra's Pathfinding Algorithm (Uniform Cost Search).
 *
 * Cost function: f(n) = g(n), evaluating nodes strictly by accumulated travel distance.
 * Guarantees shortest path on unit-cost orthogonal mazes identical to BFS.
 */
public class DijkstraSearch implements MazeSolver {

    private record Node(Position pos, int g, long sequence) implements Comparable<Node> {
        @Override
        public int compareTo(Node other) {
            int cmp = Integer.compare(this.g, other.g);
            if (cmp != 0) {
                return cmp;
            }
            return Long.compare(this.sequence, other.sequence);
        }
    }

    @Override
    public AlgorithmType getAlgorithmType() {
        return AlgorithmType.DIJKSTRA;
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
            return new SearchResult(AlgorithmType.DIJKSTRA, false, List.of(), 0, 0, durationNanos, events);
        }

        if (customStart.equals(customGoal)) {
            List<Position> path = List.of(customStart);
            events.add(SearchEvent.frontierAdded(stepIndex++, customStart));
            events.add(SearchEvent.cellExplored(stepIndex++, customStart));
            events.add(SearchEvent.pathFound(stepIndex, customStart, path));
            long durationNanos = Math.max(1L, System.nanoTime() - t0);
            return new SearchResult(AlgorithmType.DIJKSTRA, true, path, 1, 1, durationNanos, events);
        }

        int[][] dist = new int[rows][cols];
        for (int r = 0; r < rows; r++) {
            Arrays.fill(dist[r], Integer.MAX_VALUE);
        }
        Position[][] parent = new Position[rows][cols];
        boolean[][] visited = new boolean[rows][cols];

        PriorityQueue<Node> pq = new PriorityQueue<>();
        long seqCounter = 0;

        dist[customStart.row()][customStart.col()] = 0;
        pq.add(new Node(customStart, 0, seqCounter++));
        events.add(SearchEvent.frontierAdded(stepIndex++, customStart));

        int exploredCount = 0;
        int frontierCount = 1;
        boolean found = false;

        while (!pq.isEmpty()) {
            Node curr = pq.poll();
            Position u = curr.pos();

            if (visited[u.row()][u.col()]) {
                continue;
            }
            visited[u.row()][u.col()] = true;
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
                    int newDist = curr.g() + 1;
                    if (newDist < dist[nr][nc]) {
                        dist[nr][nc] = newDist;
                        parent[nr][nc] = u;
                        pq.add(new Node(new Position(nr, nc), newDist, seqCounter++));
                        frontierCount++;
                        events.add(SearchEvent.frontierAdded(stepIndex++, new Position(nr, nc)));
                    }
                }
            }
        }

        List<Position> path = List.of();
        if (found) {
            path = reconstructPath(parent, customStart, customGoal);
            events.add(SearchEvent.pathFound(stepIndex, customGoal, path));
        }

        long durationNanos = Math.max(1L, System.nanoTime() - t0);
        return new SearchResult(AlgorithmType.DIJKSTRA, found, path, exploredCount, frontierCount, durationNanos, events);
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
