package com.mazelab.model;

/**
 * Dimension presets and validation utilities for MazeLab grids.
 * In a tile-based corridor-and-wall maze, physical dimensions must be odd and at least 3x3.
 */
public final class MazeDimensions {

    public static final int MIN_DIMENSION = 3;

    // Standard GUI / benchmark presets (physical grid dimensions)
    public static final int SMALL_ROWS = 15;
    public static final int SMALL_COLS = 15;

    public static final int MEDIUM_ROWS = 31;
    public static final int MEDIUM_COLS = 31;

    public static final int LARGE_ROWS = 51;
    public static final int LARGE_COLS = 51;

    public static final int XLARGE_ROWS = 101;
    public static final int XLARGE_COLS = 101;

    private MazeDimensions() {
        // Utility class
    }

    /**
     * Validates that the specified dimensions meet maze structural constraints:
     * rows >= 3, cols >= 3, and both rows and cols are odd numbers.
     *
     * @param rows physical row count
     * @param cols physical column count
     * @throws IllegalArgumentException if dimensions are invalid
     */
    public static void validateDimensions(int rows, int cols) {
        if (rows < MIN_DIMENSION || cols < MIN_DIMENSION) {
            throw new IllegalArgumentException(
                    "Dimensions must be at least " + MIN_DIMENSION + "x" + MIN_DIMENSION + ", got: " + rows + "x" + cols
            );
        }
        if (rows % 2 == 0) {
            throw new IllegalArgumentException("Row count must be an odd integer, got: " + rows);
        }
        if (cols % 2 == 0) {
            throw new IllegalArgumentException("Column count must be an odd integer, got: " + cols);
        }
    }

    /**
     * Checks whether the specified dimensions are valid without throwing an exception.
     *
     * @param rows physical row count
     * @param cols physical column count
     * @return true if valid, false otherwise
     */
    public static boolean isValid(int rows, int cols) {
        return rows >= MIN_DIMENSION && cols >= MIN_DIMENSION && rows % 2 != 0 && cols % 2 != 0;
    }
}
