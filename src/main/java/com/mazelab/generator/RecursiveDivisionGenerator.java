package com.mazelab.generator;

import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.MazeDimensions;
import com.mazelab.model.Position;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.Random;

/**
 * Deterministic maze generator using iterative recursive division.
 *
 * Characteristics:
 * - Starts with an open interior, then bisects chambers with wall dividers and single passageways.
 * - Creates geometric rooms and long straight avenues, ideal for testing heuristic pathfinding vs blind search.
 * - Iterative implementation using an explicit heap stack, avoiding JVM recursion.
 */
public class RecursiveDivisionGenerator implements MazeGenerator {

    private record Chamber(int r1, int r2, int c1, int c2) {}

    @Override
    public Maze generate(int rows, int cols, long seed) {
        MazeDimensions.validateDimensions(rows, cols);

        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            Arrays.fill(grid[r], CellType.OPEN);
        }

        // Perimeter boundary walls
        for (int c = 0; c < cols; c++) {
            grid[0][c] = CellType.WALL;
            grid[rows - 1][c] = CellType.WALL;
        }
        for (int r = 0; r < rows; r++) {
            grid[r][0] = CellType.WALL;
            grid[r][cols - 1] = CellType.WALL;
        }

        Random rng = new Random(seed);
        Deque<Chamber> stack = new ArrayDeque<>();
        stack.push(new Chamber(1, rows - 2, 1, cols - 2));

        while (!stack.isEmpty()) {
            Chamber ch = stack.pop();
            int height = ch.r2 - ch.r1 + 1;
            int width = ch.c2 - ch.c1 + 1;

            if (height < 3 || width < 3) {
                continue;
            }

            boolean bisectHorizontal;
            if (height > width) {
                bisectHorizontal = true;
            } else if (width > height) {
                bisectHorizontal = false;
            } else {
                bisectHorizontal = rng.nextBoolean();
            }

            if (bisectHorizontal) {
                // Pick even wall row between r1 and r2
                int minWall = ch.r1 + 1;
                if (minWall % 2 != 0) minWall++;
                int maxWall = ch.r2 - 1;
                if (maxWall % 2 != 0) maxWall--;

                if (minWall > maxWall) continue;

                int wallCount = (maxWall - minWall) / 2 + 1;
                int wallRow = minWall + rng.nextInt(wallCount) * 2;

                // Pick odd passage col between c1 and c2
                int minPass = ch.c1;
                if (minPass % 2 == 0) minPass++;
                int maxPass = ch.c2;
                if (maxPass % 2 == 0) maxPass--;

                int passCount = (maxPass - minPass) / 2 + 1;
                int passCol = (passCount > 0) ? minPass + rng.nextInt(passCount) * 2 : ch.c1;

                // Build wall across chamber
                for (int c = ch.c1; c <= ch.c2; c++) {
                    if (c != passCol) {
                        grid[wallRow][c] = CellType.WALL;
                    }
                }

                stack.push(new Chamber(ch.r1, wallRow - 1, ch.c1, ch.c2));
                stack.push(new Chamber(wallRow + 1, ch.r2, ch.c1, ch.c2));
            } else {
                // Pick even wall col between c1 and c2
                int minWall = ch.c1 + 1;
                if (minWall % 2 != 0) minWall++;
                int maxWall = ch.c2 - 1;
                if (maxWall % 2 != 0) maxWall--;

                if (minWall > maxWall) continue;

                int wallCount = (maxWall - minWall) / 2 + 1;
                int wallCol = minWall + rng.nextInt(wallCount) * 2;

                // Pick odd passage row between r1 and r2
                int minPass = ch.r1;
                if (minPass % 2 == 0) minPass++;
                int maxPass = ch.r2;
                if (maxPass % 2 == 0) maxPass--;

                int passCount = (maxPass - minPass) / 2 + 1;
                int passRow = (passCount > 0) ? minPass + rng.nextInt(passCount) * 2 : ch.r1;

                // Build wall across chamber
                for (int r = ch.r1; r <= ch.r2; r++) {
                    if (r != passRow) {
                        grid[r][wallCol] = CellType.WALL;
                    }
                }

                stack.push(new Chamber(ch.r1, ch.r2, ch.c1, wallCol - 1));
                stack.push(new Chamber(ch.r1, ch.r2, wallCol + 1, ch.c2));
            }
        }

        // Guarantee start and goal open
        grid[1][1] = CellType.OPEN;
        grid[rows - 2][cols - 2] = CellType.OPEN;

        Position start = new Position(1, 1);
        Position goal = new Position(rows - 2, cols - 2);

        return new Maze(rows, cols, grid, start, goal);
    }
}
