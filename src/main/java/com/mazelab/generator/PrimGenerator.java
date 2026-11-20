package com.mazelab.generator;

import com.mazelab.model.CellType;
import com.mazelab.model.Direction;
import com.mazelab.model.Maze;
import com.mazelab.model.MazeDimensions;
import com.mazelab.model.Position;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Deterministic maze generator using Randomized Prim's algorithm.
 *
 * Characteristics:
 * - Grows outward from a starting seed cell, generating radial patterns with organic branching.
 * - Deterministic reproducibility: same seed + dimensions yield identical layouts.
 * - Iterative implementation on the heap with zero recursion.
 */
public class PrimGenerator implements MazeGenerator {

    private record FrontierWall(int wallRow, int wallCol, int targetRow, int targetCol) {}

    @Override
    public Maze generate(int rows, int cols, long seed) {
        MazeDimensions.validateDimensions(rows, cols);

        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            Arrays.fill(grid[r], CellType.WALL);
        }

        Random rng = new Random(seed);
        List<FrontierWall> wallList = new ArrayList<>();

        // Start at upper-left logical cell (1, 1)
        grid[1][1] = CellType.OPEN;
        addFrontierWalls(1, 1, rows, cols, grid, wallList);

        while (!wallList.isEmpty()) {
            // Pick a random wall from the frontier list
            int idx = rng.nextInt(wallList.size());
            // Fast swap-remove
            FrontierWall chosen = wallList.get(idx);
            int lastIdx = wallList.size() - 1;
            wallList.set(idx, wallList.get(lastIdx));
            wallList.remove(lastIdx);

            if (grid[chosen.targetRow][chosen.targetCol] == CellType.WALL) {
                // Carve wall and destination cell
                grid[chosen.wallRow][chosen.wallCol] = CellType.OPEN;
                grid[chosen.targetRow][chosen.targetCol] = CellType.OPEN;

                addFrontierWalls(chosen.targetRow, chosen.targetCol, rows, cols, grid, wallList);
            }
        }

        Position start = new Position(1, 1);
        Position goal = new Position(rows - 2, cols - 2);

        return new Maze(rows, cols, grid, start, goal);
    }

    private void addFrontierWalls(int r, int c, int rows, int cols, CellType[][] grid, List<FrontierWall> walls) {
        for (Direction dir : Direction.values()) {
            int wallR = r + dir.getDeltaRow();
            int wallC = c + dir.getDeltaCol();
            int targetR = r + dir.getDeltaRow() * 2;
            int targetC = c + dir.getDeltaCol() * 2;

            if (targetR >= 1 && targetR < rows - 1 && targetC >= 1 && targetC < cols - 1) {
                if (grid[targetR][targetC] == CellType.WALL) {
                    walls.add(new FrontierWall(wallR, wallC, targetR, targetC));
                }
            }
        }
    }
}
