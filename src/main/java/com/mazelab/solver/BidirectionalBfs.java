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
import java.util.Objects;

/**
 * Bidirectional Breadth-First Search.
 *
 * Simultaneously expands two search waves—one forward from the start node,
 * and one backward from the goal node—until the two search frontiers intersect.
 *
 * Guarantees shortest path optimality while reducing search volume from O(b^d) to O(2 * b^(d/2)).
 */
public class BidirectionalBfs implements MazeSolver {

    @Override
    public AlgorithmType getAlgorithmType() {
        return AlgorithmType.BIDIRECTIONAL_BFS;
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
            return new SearchResult(AlgorithmType.BIDIRECTIONAL_BFS, false, List.of(), 0, 0, durationNanos, events);
        }

        if (customStart.equals(customGoal)) {
            List<Position> path = List.of(customStart);
            events.add(SearchEvent.frontierAdded(stepIndex++, customStart));
            events.add(SearchEvent.cellExplored(stepIndex++, customStart));
            events.add(SearchEvent.pathFound(stepIndex, customStart, path));
            long durationNanos = Math.max(1L, System.nanoTime() - t0);
            return new SearchResult(AlgorithmType.BIDIRECTIONAL_BFS, true, path, 1, 1, durationNanos, events);
        }

        boolean[][] forwardVisited = new boolean[rows][cols];
        boolean[][] backwardVisited = new boolean[rows][cols];
        Position[][] forwardParent = new Position[rows][cols];
        Position[][] backwardParent = new Position[rows][cols];

        Deque<Position> forwardQueue = new ArrayDeque<>();
        Deque<Position> backwardQueue = new ArrayDeque<>();

        forwardQueue.add(customStart);
        forwardVisited[customStart.row()][customStart.col()] = true;
        events.add(SearchEvent.frontierAdded(stepIndex++, customStart));

        backwardQueue.add(customGoal);
        backwardVisited[customGoal.row()][customGoal.col()] = true;
        events.add(SearchEvent.frontierAdded(stepIndex++, customGoal));

        int exploredCount = 0;
        int frontierCount = 2;
        Position intersection = null;

        while (!forwardQueue.isEmpty() && !backwardQueue.isEmpty()) {
            // Expand smaller frontier (or alternate)
            boolean stepForward = forwardQueue.size() <= backwardQueue.size();

            Deque<Position> q = stepForward ? forwardQueue : backwardQueue;
            boolean[][] myVisited = stepForward ? forwardVisited : backwardVisited;
            boolean[][] otherVisited = stepForward ? backwardVisited : forwardVisited;
            Position[][] myParent = stepForward ? forwardParent : backwardParent;

            Position curr = q.poll();
            exploredCount++;
            events.add(SearchEvent.cellExplored(stepIndex++, curr));

            if (otherVisited[curr.row()][curr.col()]) {
                intersection = curr;
                break;
            }

            for (Direction dir : Direction.values()) {
                int nr = curr.row() + dir.getDeltaRow();
                int nc = curr.col() + dir.getDeltaCol();

                if (maze.isOpen(nr, nc) && !myVisited[nr][nc]) {
                    myVisited[nr][nc] = true;
                    Position next = new Position(nr, nc);
                    myParent[nr][nc] = curr;
                    q.add(next);
                    frontierCount++;
                    events.add(SearchEvent.frontierAdded(stepIndex++, next));

                    if (otherVisited[nr][nc]) {
                        intersection = next;
                        break;
                    }
                }
            }

            if (intersection != null) {
                break;
            }
        }

        List<Position> path = List.of();
        boolean found = (intersection != null);

        if (found) {
            path = buildBidirectionalPath(forwardParent, backwardParent, customStart, customGoal, intersection);
            events.add(SearchEvent.pathFound(stepIndex, customGoal, path));
        }

        long durationNanos = Math.max(1L, System.nanoTime() - t0);
        return new SearchResult(AlgorithmType.BIDIRECTIONAL_BFS, found, path, exploredCount, frontierCount, durationNanos, events);
    }

    private List<Position> buildBidirectionalPath(Position[][] forwardParent, Position[][] backwardParent,
                                                  Position start, Position goal, Position intersection) {
        List<Position> startToIntersection = new ArrayList<>();
        Position curr = intersection;
        while (curr != null) {
            startToIntersection.add(curr);
            if (curr.equals(start)) break;
            curr = forwardParent[curr.row()][curr.col()];
        }
        Collections.reverse(startToIntersection);

        List<Position> intersectionToGoal = new ArrayList<>();
        curr = backwardParent[intersection.row()][intersection.col()];
        while (curr != null) {
            intersectionToGoal.add(curr);
            if (curr.equals(goal)) break;
            curr = backwardParent[curr.row()][curr.col()];
        }

        List<Position> fullPath = new ArrayList<>(startToIntersection.size() + intersectionToGoal.size());
        fullPath.addAll(startToIntersection);
        fullPath.addAll(intersectionToGoal);
        return Collections.unmodifiableList(fullPath);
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
