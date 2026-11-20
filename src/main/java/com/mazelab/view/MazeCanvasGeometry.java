package com.mazelab.view;

import com.mazelab.model.Position;

/**
 * Pure mathematical coordinate geometry and aspect-ratio preservation calculations for MazeCanvas.
 * Decoupled from the JavaFX graphical toolkit to enable headless unit testing.
 */
public final class MazeCanvasGeometry {

    public static final double MIN_CELL_SIZE = 1.0;

    private MazeCanvasGeometry() {
        // Utility class
    }

    /**
     * Dynamically computes the aspect-preserving integer cell size for the given viewport dimensions
     * and grid dimensions.
     *
     * @param availableWidth  width of the available canvas viewport
     * @param availableHeight height of the available canvas viewport
     * @param rows            number of grid rows
     * @param cols            number of grid columns
     * @return integer-aligned cell size (at least 1.0), or 0.0 if inputs are non-positive
     */
    public static double computeCellSize(double availableWidth, double availableHeight, int rows, int cols) {
        if (!Double.isFinite(availableWidth) || !Double.isFinite(availableHeight) ||
                availableWidth <= 0 || availableHeight <= 0 || rows <= 0 || cols <= 0) {
            return 0.0;
        }

        double cellW = availableWidth / cols;
        double cellH = availableHeight / rows;
        double size = Math.floor(Math.min(cellW, cellH));

        return Math.max(MIN_CELL_SIZE, size);
    }

    /**
     * Computes the horizontal offset to center the grid within the viewport.
     *
     * @param availableWidth width of the viewport
     * @param cols           number of columns
     * @param cellSize       cell size in pixels
     * @return horizontal offset in pixels, integer-aligned
     */
    public static double computeOffsetX(double availableWidth, int cols, double cellSize) {
        if (!Double.isFinite(availableWidth) || !Double.isFinite(cellSize) ||
                availableWidth <= 0 || cols <= 0 || cellSize <= 0) {
            return 0.0;
        }
        double totalWidth = cols * cellSize;
        return Math.max(0.0, Math.floor((availableWidth - totalWidth) / 2.0));
    }

    /**
     * Computes the vertical offset to center the grid within the viewport.
     *
     * @param availableHeight height of the viewport
     * @param rows            number of rows
     * @param cellSize        cell size in pixels
     * @return vertical offset in pixels, integer-aligned
     */
    public static double computeOffsetY(double availableHeight, int rows, double cellSize) {
        if (!Double.isFinite(availableHeight) || !Double.isFinite(cellSize) ||
                availableHeight <= 0 || rows <= 0 || cellSize <= 0) {
            return 0.0;
        }
        double totalHeight = rows * cellSize;
        return Math.max(0.0, Math.floor((availableHeight - totalHeight) / 2.0));
    }

    /**
     * Computes both horizontal and vertical offsets as a double array [offsetX, offsetY].
     *
     * @param availableWidth  viewport width
     * @param availableHeight viewport height
     * @param rows            number of rows
     * @param cols            number of columns
     * @param cellSize        cell size in pixels
     * @return array of [offsetX, offsetY]
     */
    public static double[] computeOffsets(double availableWidth, double availableHeight, int rows, int cols, double cellSize) {
        return new double[]{
                computeOffsetX(availableWidth, cols, cellSize),
                computeOffsetY(availableHeight, rows, cellSize)
        };
    }

    /**
     * Converts a cell column index to screen X coordinate.
     *
     * @param col      column index
     * @param cellSize cell size in pixels
     * @param offsetX  grid horizontal offset
     * @return screen X coordinate
     */
    public static double cellToScreenX(int col, double cellSize, double offsetX) {
        return offsetX + col * cellSize;
    }

    /**
     * Converts a cell row index to screen Y coordinate.
     *
     * @param row      row index
     * @param cellSize cell size in pixels
     * @param offsetY  grid vertical offset
     * @return screen Y coordinate
     */
    public static double cellToScreenY(int row, double cellSize, double offsetY) {
        return offsetY + row * cellSize;
    }

    /**
     * Converts a cell (row, col) to screen [x, y] coordinates.
     *
     * @param row      row index
     * @param col      column index
     * @param cellSize cell size in pixels
     * @param offsetX  grid horizontal offset
     * @param offsetY  grid vertical offset
     * @return array of [screenX, screenY]
     */
    public static double[] cellToScreen(int row, int col, double cellSize, double offsetX, double offsetY) {
        return new double[]{
                cellToScreenX(col, cellSize, offsetX),
                cellToScreenY(row, cellSize, offsetY)
        };
    }

    /**
     * Maps a screen coordinate (x, y) to the corresponding grid cell Position,
     * or returns null if the coordinate is outside the rendered grid bounds.
     *
     * @param screenX         screen X coordinate
     * @param screenY         screen Y coordinate
     * @param availableWidth  viewport width
     * @param availableHeight viewport height
     * @param rows            number of grid rows
     * @param cols            number of grid columns
     * @return the Position of the cell, or null if outside grid
     */
    public static Position pointToCell(double screenX, double screenY, double availableWidth, double availableHeight, int rows, int cols) {
        if (!Double.isFinite(screenX) || !Double.isFinite(screenY)) {
            return null;
        }

        double cellSize = computeCellSize(availableWidth, availableHeight, rows, cols);
        if (cellSize <= 0) {
            return null;
        }

        double offsetX = computeOffsetX(availableWidth, cols, cellSize);
        double offsetY = computeOffsetY(availableHeight, rows, cellSize);

        double totalWidth = cols * cellSize;
        double totalHeight = rows * cellSize;

        if (screenX < offsetX || screenX >= offsetX + totalWidth ||
                screenY < offsetY || screenY >= offsetY + totalHeight) {
            return null;
        }

        int col = (int) Math.floor((screenX - offsetX) / cellSize);
        int row = (int) Math.floor((screenY - offsetY) / cellSize);

        if (row >= 0 && row < rows && col >= 0 && col < cols) {
            return new Position(row, col);
        }

        return null;
    }

    /**
     * Checks whether a screen coordinate falls within the rendered grid area.
     *
     * @param screenX         screen X coordinate
     * @param screenY         screen Y coordinate
     * @param availableWidth  viewport width
     * @param availableHeight viewport height
     * @param rows            number of grid rows
     * @param cols            number of grid columns
     * @return true if inside the grid, false otherwise
     */
    public static boolean isWithinGridBounds(double screenX, double screenY, double availableWidth, double availableHeight, int rows, int cols) {
        return pointToCell(screenX, screenY, availableWidth, availableHeight, rows, cols) != null;
    }
}
