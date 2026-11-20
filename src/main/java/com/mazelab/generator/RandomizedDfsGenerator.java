package com.mazelab.generator;

import com.mazelab.model.CellType;
import com.mazelab.model.Direction;
import com.mazelab.model.Maze;
import com.mazelab.model.MazeDimensions;
import com.mazelab.model.Position;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * Deterministic maze generator using iterative randomized depth-first search
 * (recursive-backtracking with an explicit heap stack, avoiding JVM call-stack recursion).
 *
 * Guarantees:
 * 1. Deterministic reproducibility: same seed and dimensions produce identical maze topology.
 * 2. Spanning tree: all logical cells are open and mutually reachable with zero cycles (perfect maze).
 * 3. Stack safety: executes iteratively on the heap, supporting large grids (e.g. 201x201+) safely.
 * 4. Guaranteed start at (1, 1) and goal at (rows - 2, cols - 2).
 */
public class RandomizedDfsGenerator implements MazeGenerator {

    @Override
    public Maze generate(int rows, int cols, long seed) {
        MazeDimensions.validateDimensions(rows, cols);

        // Allocate physical tile grid initialized to WALL
        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            Arrays.fill(grid[r], CellType.WALL);
        }

        Random rng = new Random(seed);
        Deque<Position> stack = new ArrayDeque<>();

        // Start carve from upper-left logical cell (1, 1)
        Position initial = new Position(1, 1);
        grid[1][1] = CellType.OPEN;
        stack.push(initial);

        List<Position> unvisitedNeighbors = new ArrayList<>(4);

        while (!stack.isEmpty()) {
            Position current = stack.peek();
            unvisitedNeighbors.clear();

            // Probe 4 cardinal directions 2 cells away
            for (Direction dir : Direction.values()) {
                int nextRow = current.row() + dir.getDeltaRow() * 2;
                int nextCol = current.col() + dir.getDeltaCol() * 2;

                // Logical cells reside in bounds [1, rows - 2] x [1, cols - 2]
                if (nextRow >= 1 && nextRow < rows - 1 && nextCol >= 1 && nextCol < cols - 1) {
                    if (grid[nextRow][nextCol] == CellType.WALL) {
                        unvisitedNeighbors.add(new Position(nextRow, nextCol));
                    }
                }
            }

            if (!unvisitedNeighbors.isEmpty()) {
                // Select a candidate randomly using seeded PRNG
                int choice = rng.nextInt(unvisitedNeighbors.size());
                Position next = unvisitedNeighbors.get(choice);

                // Carve intervening wall
                int wallRow = (current.row() + next.row()) / 2;
                int wallCol = (current.col() + next.col()) / 2;
                grid[wallRow][wallCol] = CellType.OPEN;

                // Carve candidate cell
                grid[next.row()][next.col()] = CellType.OPEN;

                // Push candidate to heap stack
                stack.push(next);
            } else {
                // Backtrack
                stack.pop();
            }
        }

        Position start = new Position(1, 1);
        Position goal = new Position(rows - 2, cols - 2);

        return new Maze(rows, cols, grid, start, goal);
    }
}
