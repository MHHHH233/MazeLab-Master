package com.mazelab.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * An immutable 2D grid matrix representing a maze.
 * Ensures perimeter walls are intact, dimensions are odd and >= 3,
 * and start/goal positions are open and within bounds.
 */
public final class Maze {

    private final int rows;
    private final int cols;
    private final CellType[][] grid;
    private final Position start;
    private final Position goal;

    /**
     * Constructs an immutable Maze instance with validation and defensive copying.
     *
     * @param rows  total physical rows (must be odd and >= 3)
     * @param cols  total physical columns (must be odd and >= 3)
     * @param grid  2D grid of CellType (defensively copied)
     * @param start start Position (must be OPEN and within bounds)
     * @param goal  goal Position (must be OPEN and within bounds)
     * @throws IllegalArgumentException if dimensions, perimeter, or start/goal invariants are violated
     * @throws NullPointerException     if grid, any grid row, start, or goal is null
     */
    public Maze(int rows, int cols, CellType[][] grid, Position start, Position goal) {
        validateDimensions(rows, cols);

        Objects.requireNonNull(grid, "Grid cannot be null");
        if (grid.length != rows) {
            throw new IllegalArgumentException("Grid row count " + grid.length + " does not match rows " + rows);
        }

        Objects.requireNonNull(start, "Start position cannot be null");
        Objects.requireNonNull(goal, "Goal position cannot be null");

        this.rows = rows;
        this.cols = cols;
        this.grid = new CellType[rows][cols];

        for (int r = 0; r < rows; r++) {
            CellType[] rowArr = grid[r];
            Objects.requireNonNull(rowArr, "Grid row " + r + " cannot be null");
            if (rowArr.length != cols) {
                throw new IllegalArgumentException("Grid row " + r + " length " + rowArr.length + " does not match cols " + cols);
            }
            for (int c = 0; c < cols; c++) {
                CellType cell = rowArr[c];
                Objects.requireNonNull(cell, "Grid cell at (" + r + ", " + c + ") cannot be null");
                this.grid[r][c] = cell;
            }
        }

        validatePerimeter();

        if (!isInBounds(start)) {
            throw new IllegalArgumentException("Start position " + start + " is out of bounds");
        }
        if (!isOpen(start)) {
            throw new IllegalArgumentException("Start position " + start + " must be an OPEN cell");
        }

        if (!isInBounds(goal)) {
            throw new IllegalArgumentException("Goal position " + goal + " is out of bounds");
        }
        if (!isOpen(goal)) {
            throw new IllegalArgumentException("Goal position " + goal + " must be an OPEN cell");
        }

        this.start = start;
        this.goal = goal;
    }

    private static void validateDimensions(int rows, int cols) {
        if (rows < 3 || cols < 3) {
            throw new IllegalArgumentException("Maze dimensions must be at least 3x3, got: " + rows + "x" + cols);
        }
        if (rows % 2 == 0 || cols % 2 == 0) {
            throw new IllegalArgumentException("Maze dimensions must be odd, got: " + rows + "x" + cols);
        }
    }

    private void validatePerimeter() {
        // Top and bottom boundaries
        for (int c = 0; c < cols; c++) {
            if (grid[0][c] != CellType.WALL) {
                throw new IllegalArgumentException("Perimeter wall missing at (0, " + c + ")");
            }
            if (grid[rows - 1][c] != CellType.WALL) {
                throw new IllegalArgumentException("Perimeter wall missing at (" + (rows - 1) + ", " + c + ")");
            }
        }
        // Left and right boundaries
        for (int r = 0; r < rows; r++) {
            if (grid[r][0] != CellType.WALL) {
                throw new IllegalArgumentException("Perimeter wall missing at (" + r + ", 0)");
            }
            if (grid[r][cols - 1] != CellType.WALL) {
                throw new IllegalArgumentException("Perimeter wall missing at (" + r + ", " + (cols - 1) + ")");
            }
        }
    }

    public int getRows() {
        return rows;
    }

    public int getCols() {
        return cols;
    }

    public CellType getCellType(int row, int col) {
        if (!isInBounds(row, col)) {
            throw new IndexOutOfBoundsException("Coordinates out of bounds: (" + row + ", " + col + ")");
        }
        return grid[row][col];
    }

    public CellType getCellType(Position pos) {
        Objects.requireNonNull(pos, "Position cannot be null");
        return getCellType(pos.row(), pos.col());
    }

    public boolean isOpen(Position pos) {
        Objects.requireNonNull(pos, "Position cannot be null");
        return isOpen(pos.row(), pos.col());
    }

    public boolean isOpen(int row, int col) {
        return isInBounds(row, col) && grid[row][col] == CellType.OPEN;
    }

    public boolean isWall(Position pos) {
        Objects.requireNonNull(pos, "Position cannot be null");
        return isWall(pos.row(), pos.col());
    }

    public boolean isWall(int row, int col) {
        return isInBounds(row, col) && grid[row][col] == CellType.WALL;
    }

    public boolean isInBounds(Position pos) {
        return pos != null && isInBounds(pos.row(), pos.col());
    }

    public boolean isInBounds(int row, int col) {
        return row >= 0 && row < rows && col >= 0 && col < cols;
    }

    public Position getStart() {
        return start;
    }

    public Position getGoal() {
        return goal;
    }

    /**
     * Returns an unmodifiable list of passable (OPEN) orthogonal neighbors for the given position.
     * Evaluated in deterministic order: UP, DOWN, LEFT, RIGHT.
     *
     * @param pos the current position
     * @return unmodifiable list of adjacent open positions
     */
    public List<Position> getPassableNeighbors(Position pos) {
        Objects.requireNonNull(pos, "Position cannot be null");
        if (!isInBounds(pos)) {
            return List.of();
        }

        List<Position> neighbors = new ArrayList<>(4);
        for (Direction dir : Direction.values()) {
            Position next = pos.translate(dir.getDeltaRow(), dir.getDeltaCol());
            if (isInBounds(next) && isOpen(next)) {
                neighbors.add(next);
            }
        }
        return Collections.unmodifiableList(neighbors);
    }

    /**
     * Alias for getPassableNeighbors for interface consistency across contracts.
     *
     * @param pos the current position
     * @return unmodifiable list of adjacent open positions
     */
    public List<Position> getOrthogonalNeighbors(Position pos) {
        return getPassableNeighbors(pos);
    }

    /**
     * Returns a deep defensive copy of the maze grid.
     *
     * @return a copy of the CellType 2D matrix
     */
    public CellType[][] getGridCopy() {
        CellType[][] copy = new CellType[rows][cols];
        for (int r = 0; r < rows; r++) {
            System.arraycopy(grid[r], 0, copy[r], 0, cols);
        }
        return copy;
    }

    /**
     * Creates a new Maze instance with the specified cell updated.
     * Perimeter boundary walls and start/goal cells cannot be converted into walls.
     *
     * @param row  cell row index
     * @param col  cell column index
     * @param type target CellType
     * @return a new Maze snapshot with the updated cell
     */
    public Maze withCell(int row, int col, CellType type) {
        Objects.requireNonNull(type, "CellType cannot be null");
        if (!isInBounds(row, col)) {
            throw new IndexOutOfBoundsException("Coordinates out of bounds: (" + row + ", " + col + ")");
        }
        if (row == 0 || row == rows - 1 || col == 0 || col == cols - 1) {
            throw new IllegalArgumentException("Cannot modify perimeter wall at (" + row + ", " + col + ")");
        }
        Position pos = new Position(row, col);
        if (type == CellType.WALL && (pos.equals(start) || pos.equals(goal))) {
            throw new IllegalArgumentException("Cannot turn start or goal position into a wall: " + pos);
        }
        if (grid[row][col] == type) {
            return this;
        }

        CellType[][] newGrid = getGridCopy();
        newGrid[row][col] = type;
        return new Maze(rows, cols, newGrid, start, goal);
    }

    /**
     * Creates a new Maze instance with updated start and goal positions.
     *
     * @param newStart new start position (must be within bounds and open)
     * @param newGoal  new goal position (must be within bounds and open)
     * @return a new Maze snapshot with updated start and goal
     */
    public Maze withStartAndGoal(Position newStart, Position newGoal) {
        Objects.requireNonNull(newStart, "New start position cannot be null");
        Objects.requireNonNull(newGoal, "New goal position cannot be null");
        if (!isInBounds(newStart) || !isOpen(newStart)) {
            throw new IllegalArgumentException("Start position must be within bounds and open: " + newStart);
        }
        if (!isInBounds(newGoal) || !isOpen(newGoal)) {
            throw new IllegalArgumentException("Goal position must be within bounds and open: " + newGoal);
        }
        return new Maze(rows, cols, getGridCopy(), newStart, newGoal);
    }
}
