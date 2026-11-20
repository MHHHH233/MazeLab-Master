package com.mazelab.generator;

import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.MazeDimensions;
import com.mazelab.model.Position;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Deterministic maze generator using Randomized Kruskal's algorithm with Disjoint-Set Union (DSU).
 *
 * Characteristics:
 * - Generates uniform spanning trees with high branching factor and many short dead ends.
 * - Deterministic reproducibility: identical dimensions and seed reproduce identical layouts.
 * - Iterative implementation with zero recursion.
 */
public class KruskalGenerator implements MazeGenerator {

    private record Wall(int wallRow, int wallCol, int cell1Row, int cell1Col, int cell2Row, int cell2Col) {}

    private static class DisjointSet {
        private final int[] parent;
        private final int[] rank;

        DisjointSet(int size) {
            parent = new int[size];
            rank = new int[size];
            for (int i = 0; i < size; i++) {
                parent[i] = i;
            }
        }

        int find(int i) {
            int root = i;
            while (root != parent[root]) {
                root = parent[root];
            }
            // Path compression
            int curr = i;
            while (curr != root) {
                int nxt = parent[curr];
                parent[curr] = root;
                curr = nxt;
            }
            return root;
        }

        boolean union(int i, int j) {
            int rootI = find(i);
            int rootJ = find(j);
            if (rootI == rootJ) {
                return false;
            }
            if (rank[rootI] < rank[rootJ]) {
                parent[rootI] = rootJ;
            } else if (rank[rootI] > rank[rootJ]) {
                parent[rootJ] = rootI;
            } else {
                parent[rootJ] = rootI;
                rank[rootI]++;
            }
            return true;
        }
    }

    @Override
    public Maze generate(int rows, int cols, long seed) {
        MazeDimensions.validateDimensions(rows, cols);

        CellType[][] grid = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            Arrays.fill(grid[r], CellType.WALL);
        }

        // Open all logical cells (odd row, odd col)
        int logicalRows = (rows - 1) / 2;
        int logicalCols = (cols - 1) / 2;
        int totalLogicalCells = logicalRows * logicalCols;

        for (int lr = 0; lr < logicalRows; lr++) {
            for (int lc = 0; lc < logicalCols; lc++) {
                grid[lr * 2 + 1][lc * 2 + 1] = CellType.OPEN;
            }
        }

        DisjointSet dsu = new DisjointSet(totalLogicalCells);
        List<Wall> walls = new ArrayList<>();

        // Enumerate all candidate internal walls separating adjacent logical cells
        for (int lr = 0; lr < logicalRows; lr++) {
            for (int lc = 0; lc < logicalCols; lc++) {
                int cellIndex = lr * logicalCols + lc;
                int physicalR = lr * 2 + 1;
                int physicalC = lc * 2 + 1;

                // Horizontal wall to right neighbor
                if (lc + 1 < logicalCols) {
                    int rightIndex = lr * logicalCols + (lc + 1);
                    walls.add(new Wall(physicalR, physicalC + 1, cellIndex, 0, rightIndex, 0));
                }
                // Vertical wall to bottom neighbor
                if (lr + 1 < logicalRows) {
                    int bottomIndex = (lr + 1) * logicalCols + lc;
                    walls.add(new Wall(physicalR + 1, physicalC, cellIndex, 0, bottomIndex, 0));
                }
            }
        }

        // Deterministic Fisher-Yates shuffle
        Random rng = new Random(seed);
        for (int i = walls.size() - 1; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            Wall temp = walls.get(i);
            walls.set(i, walls.get(j));
            walls.set(j, temp);
        }

        // Carve walls that unite disjoint sets
        for (Wall wall : walls) {
            if (dsu.union(wall.cell1Row, wall.cell2Row)) {
                grid[wall.wallRow][wall.wallCol] = CellType.OPEN;
            }
        }

        Position start = new Position(1, 1);
        Position goal = new Position(rows - 2, cols - 2);

        return new Maze(rows, cols, grid, start, goal);
    }
}
