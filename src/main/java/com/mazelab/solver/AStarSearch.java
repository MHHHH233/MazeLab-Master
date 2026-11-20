package com.mazelab.solver;

import com.mazelab.event.SearchEvent;
import com.mazelab.model.Direction;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

/**
 * A* Pathfinding Solver utilizing Manhattan distance heuristic.
 *
 * Cost function: f(n) = g(n) + h(n)
 * - g(n): exact known path cost from start to n under unit-cost orthogonal moves
 * - h(n): Manhattan distance (|row - goalRow| + |col - goalCol|), which is admissible and consistent
 *
 * Guarantees shortest path optimality matching BFS, with deterministic tie-breaking:
 * 1. Lower f-score
 * 2. Lower h-score (closer to goal)
 * 3. FIFO insertion order sequence
 */
public class AStarSearch implements MazeSolver {

    private final HeuristicType heuristic;

    public AStarSearch() {
        this(HeuristicType.MANHATTAN);
    }

    public AStarSearch(HeuristicType heuristic) {
        this.heuristic = (heuristic != null) ? heuristic : HeuristicType.MANHATTAN;
    }

    private record Node(Position pos, int g, int h, int f, long sequence) implements Comparable<Node> {
        @Override
        public int compareTo(Node other) {
            int cmp = Integer.compare(this.f, other.f);
            if (cmp != 0) {
                return cmp;
            }
            int hCmp = Integer.compare(this.h, other.h);
            if (hCmp != 0) {
                return hCmp;
            }
            return Long.compare(this.sequence, other.sequence);
        }
    }

    @Override
    public AlgorithmType getAlgorithmType() {
        return AlgorithmType.ASTAR;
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
            return new SearchResult(AlgorithmType.ASTAR, false, List.of(), 0, 0, durationNanos, events);
        }

        int[][] gScore = new int[rows][cols];
        for (int r = 0; r < rows; r++) {
            Arrays.fill(gScore[r], Integer.MAX_VALUE);
        }

        boolean[][] closed = new boolean[rows][cols];
        Position[][] parent = new Position[rows][cols];
        PriorityQueue<Node> openSet = new PriorityQueue<>();

        long sequence = 0;
        int frontierCount = 0;
        int exploredCount = 0;

        // Initialize start cell
        gScore[customStart.row()][customStart.col()] = 0;
        int h0 = (int) Math.round(heuristic.calculate(customStart, customGoal));
        openSet.add(new Node(customStart, 0, h0, h0, sequence++));
        frontierCount++;
        events.add(SearchEvent.frontierAdded(stepIndex++, customStart));

        boolean found = false;
        List<Position> path = null;

        while (!openSet.isEmpty()) {
            Node current = openSet.poll();

            // Skip stale queue entries or already closed nodes
            if (current.g > gScore[current.pos.row()][current.pos.col()] || closed[current.pos.row()][current.pos.col()]) {
                continue;
            }
            closed[current.pos.row()][current.pos.col()] = true;

            exploredCount++;
            events.add(SearchEvent.cellExplored(stepIndex++, current.pos));

            if (current.pos.equals(customGoal)) {
                found = true;
                path = reconstructPath(parent, customStart, customGoal);
                events.add(SearchEvent.pathFound(stepIndex++, current.pos, path));
                break;
            }

            for (Direction dir : Direction.values()) {
                Position next = current.pos.translate(dir.getDeltaRow(), dir.getDeltaCol());
                if (maze.isInBounds(next) && maze.isOpen(next)) {
                    if (closed[next.row()][next.col()]) {
                        continue;
                    }
                    int tentativeG = current.g + 1;
                    if (tentativeG < gScore[next.row()][next.col()]) {
                        gScore[next.row()][next.col()] = tentativeG;
                        parent[next.row()][next.col()] = current.pos;
                        int h = (int) Math.round(heuristic.calculate(next, customGoal));
                        int f = tentativeG + h;
                        openSet.add(new Node(next, tentativeG, h, f, sequence++));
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
        return new SearchResult(AlgorithmType.ASTAR, found, path, exploredCount, frontierCount, durationNanos, events);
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
