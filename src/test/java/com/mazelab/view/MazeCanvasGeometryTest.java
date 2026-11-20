package com.mazelab.view;

import com.mazelab.model.Position;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("MazeCanvasGeometry Calculations & Aspect Ratio Preservation")
class MazeCanvasGeometryTest {

    @Nested
    @DisplayName("Aspect Ratio Preservation & Cell Sizing")
    class CellSizingTests {

        @Test
        @DisplayName("Square viewport with square grid produces uniform integer cell size")
        void squareViewportSquareGrid() {
            double size = MazeCanvasGeometry.computeCellSize(800.0, 800.0, 31, 31);
            assertEquals(25.0, size);
            assertEquals(0.0, size % 1.0, "Cell size must be integer-aligned");
        }

        @Test
        @DisplayName("Wide viewport (width constrained) cell size is constrained by height")
        void wideViewportConstrainedByHeight() {
            // 1200 / 31 = 38.7; 600 / 31 = 19.35 -> floor is 19.0
            double size = MazeCanvasGeometry.computeCellSize(1200.0, 600.0, 31, 31);
            assertEquals(19.0, size);
            assertTrue(size * 31 <= 600.0, "Total height must not exceed available height");
            assertTrue(size * 31 <= 1200.0, "Total width must not exceed available width");
        }

        @Test
        @DisplayName("Tall viewport cell size is constrained by width")
        void tallViewportConstrainedByWidth() {
            // 600 / 31 = 19.35; 1200 / 31 = 38.7 -> floor is 19.0
            double size = MazeCanvasGeometry.computeCellSize(600.0, 1200.0, 31, 31);
            assertEquals(19.0, size);
            assertTrue(size * 31 <= 600.0, "Total width must not exceed available width");
        }

        @Test
        @DisplayName("Rectangular maze with different rows and cols preserves aspect ratio")
        void rectangularMazePreservesAspect() {
            // rows = 15, cols = 45; width = 900, height = 600
            // cellW = 900 / 45 = 20.0; cellH = 600 / 15 = 40.0 -> min is 20.0
            double size = MazeCanvasGeometry.computeCellSize(900.0, 600.0, 15, 45);
            assertEquals(20.0, size);
            assertTrue(size * 45 <= 900.0);
            assertTrue(size * 15 <= 600.0);
        }

        @Test
        @DisplayName("Extreme widescreen ratio maintains square cells within bounds")
        void extremeWidescreenRatio() {
            double size = MazeCanvasGeometry.computeCellSize(1920.0, 200.0, 25, 25);
            // 200 / 25 = 8.0
            assertEquals(8.0, size);
            assertTrue(size * 25 <= 200.0);
        }

        @ParameterizedTest
        @CsvSource({
                "0.0, 500.0, 15, 15",
                "500.0, 0.0, 15, 15",
                "-100.0, 500.0, 15, 15",
                "500.0, -100.0, 15, 15",
                "500.0, 500.0, 0, 15",
                "500.0, 500.0, 15, 0",
                "500.0, 500.0, -1, 15"
        })
        @DisplayName("Non-positive viewport or grid dimensions safely return 0.0")
        void nonPositiveInputsReturnZero(double w, double h, int rows, int cols) {
            assertEquals(0.0, MazeCanvasGeometry.computeCellSize(w, h, rows, cols));
        }

        @Test
        @DisplayName("Minimum cell size is enforced when calculated size is very small")
        void minimumCellSizeEnforced() {
            // 10px / 50 cols = 0.2 -> clamped to MIN_CELL_SIZE (1.0)
            double size = MazeCanvasGeometry.computeCellSize(10.0, 10.0, 50, 50);
            assertEquals(MazeCanvasGeometry.MIN_CELL_SIZE, size);
        }
    }

    @Nested
    @DisplayName("Centering Offsets & Grid Alignment")
    class CenteringOffsetTests {

        @Test
        @DisplayName("Offsets center the rendered grid with balanced margins")
        void offsetsCenterGridAccurately() {
            double w = 1000.0;
            double h = 600.0;
            int rows = 31;
            int cols = 31;

            double cellSize = MazeCanvasGeometry.computeCellSize(w, h, rows, cols); // 19.0
            double offsetX = MazeCanvasGeometry.computeOffsetX(w, cols, cellSize);
            double offsetY = MazeCanvasGeometry.computeOffsetY(h, rows, cellSize);

            double gridWidth = cols * cellSize; // 589.0
            double gridHeight = rows * cellSize; // 589.0

            assertEquals(205.0, offsetX); // floor((1000 - 589)/2) = floor(205.5) = 205.0
            assertEquals(5.0, offsetY);   // floor((600 - 589)/2) = floor(5.5) = 5.0

            double leftMargin = offsetX;
            double rightMargin = w - (offsetX + gridWidth);
            assertTrue(Math.abs(leftMargin - rightMargin) <= 1.0, "Margins must be symmetric within 1px parity");

            double topMargin = offsetY;
            double bottomMargin = h - (offsetY + gridHeight);
            assertTrue(Math.abs(topMargin - bottomMargin) <= 1.0, "Margins must be symmetric within 1px parity");
        }

        @Test
        @DisplayName("computeOffsets returns combined [offsetX, offsetY] array")
        void combinedOffsetsArray() {
            double[] offsets = MazeCanvasGeometry.computeOffsets(800.0, 600.0, 31, 31, 19.0);
            assertNotNull(offsets);
            assertEquals(2, offsets.length);
            assertEquals(MazeCanvasGeometry.computeOffsetX(800.0, 31, 19.0), offsets[0]);
            assertEquals(MazeCanvasGeometry.computeOffsetY(600.0, 31, 19.0), offsets[1]);
        }

        @Test
        @DisplayName("Zero or negative viewport dimensions return 0.0 offset")
        void zeroViewportOffsetReturnsZero() {
            assertEquals(0.0, MazeCanvasGeometry.computeOffsetX(0.0, 15, 10.0));
            assertEquals(0.0, MazeCanvasGeometry.computeOffsetY(0.0, 15, 10.0));
            assertEquals(0.0, MazeCanvasGeometry.computeOffsetX(100.0, 0, 10.0));
            assertEquals(0.0, MazeCanvasGeometry.computeOffsetY(100.0, 0, 10.0));
        }
    }

    @Nested
    @DisplayName("Cell to Screen Transformations")
    class CellToScreenTests {

        @Test
        @DisplayName("cellToScreenX and cellToScreenY map grid indices to exact screen pixels")
        void cellToScreenExactPixels() {
            double cellSize = 20.0;
            double offsetX = 50.0;
            double offsetY = 30.0;

            assertEquals(50.0, MazeCanvasGeometry.cellToScreenX(0, cellSize, offsetX));
            assertEquals(30.0, MazeCanvasGeometry.cellToScreenY(0, cellSize, offsetY));

            assertEquals(70.0, MazeCanvasGeometry.cellToScreenX(1, cellSize, offsetX));
            assertEquals(50.0, MazeCanvasGeometry.cellToScreenY(1, cellSize, offsetY));

            assertEquals(250.0, MazeCanvasGeometry.cellToScreenX(10, cellSize, offsetX));
            assertEquals(130.0, MazeCanvasGeometry.cellToScreenY(5, cellSize, offsetY));
        }

        @Test
        @DisplayName("cellToScreen returns array [screenX, screenY]")
        void cellToScreenCombined() {
            double[] screen = MazeCanvasGeometry.cellToScreen(5, 10, 20.0, 50.0, 30.0);
            assertNotNull(screen);
            assertEquals(2, screen.length);
            assertEquals(250.0, screen[0]); // X
            assertEquals(130.0, screen[1]); // Y
        }
    }

    @Nested
    @DisplayName("Screen Point to Cell Mapping (pointToCell)")
    class PointToCellTests {

        private final double width = 800.0;
        private final double height = 600.0;
        private final int rows = 31;
        private final int cols = 31;

        @Test
        @DisplayName("Clicking inside origin cell (0, 0) returns Position(0, 0)")
        void clickOriginCell() {
            double cellSize = MazeCanvasGeometry.computeCellSize(width, height, rows, cols); // 19.0
            double offsetX = MazeCanvasGeometry.computeOffsetX(width, cols, cellSize);     // 105.0
            double offsetY = MazeCanvasGeometry.computeOffsetY(height, rows, cellSize);   // 5.0

            Position pos = MazeCanvasGeometry.pointToCell(offsetX + 1.0, offsetY + 1.0, width, height, rows, cols);
            assertNotNull(pos);
            assertEquals(new Position(0, 0), pos);
        }

        @Test
        @DisplayName("Clicking center of cell (5, 7) returns Position(5, 7)")
        void clickCenterOfCell() {
            double cellSize = MazeCanvasGeometry.computeCellSize(width, height, rows, cols);
            double offsetX = MazeCanvasGeometry.computeOffsetX(width, cols, cellSize);
            double offsetY = MazeCanvasGeometry.computeOffsetY(height, rows, cellSize);

            double targetX = offsetX + 7 * cellSize + cellSize / 2.0;
            double targetY = offsetY + 5 * cellSize + cellSize / 2.0;

            Position pos = MazeCanvasGeometry.pointToCell(targetX, targetY, width, height, rows, cols);
            assertNotNull(pos);
            assertEquals(new Position(5, 7), pos);
        }

        @Test
        @DisplayName("Clicking corner cell (rows-1, cols-1) returns Position(rows-1, cols-1)")
        void clickBottomRightCell() {
            double cellSize = MazeCanvasGeometry.computeCellSize(width, height, rows, cols);
            double offsetX = MazeCanvasGeometry.computeOffsetX(width, cols, cellSize);
            double offsetY = MazeCanvasGeometry.computeOffsetY(height, rows, cellSize);

            double targetX = offsetX + (cols - 1) * cellSize + cellSize - 0.5;
            double targetY = offsetY + (rows - 1) * cellSize + cellSize - 0.5;

            Position pos = MazeCanvasGeometry.pointToCell(targetX, targetY, width, height, rows, cols);
            assertNotNull(pos);
            assertEquals(new Position(rows - 1, cols - 1), pos);
        }

        @Test
        @DisplayName("Clicking left margin outside grid returns null")
        void clickLeftMarginReturnsNull() {
            double cellSize = MazeCanvasGeometry.computeCellSize(width, height, rows, cols);
            double offsetX = MazeCanvasGeometry.computeOffsetX(width, cols, cellSize);

            Position pos = MazeCanvasGeometry.pointToCell(offsetX - 1.0, height / 2.0, width, height, rows, cols);
            assertNull(pos);
            assertFalse(MazeCanvasGeometry.isWithinGridBounds(offsetX - 1.0, height / 2.0, width, height, rows, cols));
        }

        @Test
        @DisplayName("Clicking right margin outside grid returns null")
        void clickRightMarginReturnsNull() {
            double cellSize = MazeCanvasGeometry.computeCellSize(width, height, rows, cols);
            double offsetX = MazeCanvasGeometry.computeOffsetX(width, cols, cellSize);
            double gridWidth = cols * cellSize;

            Position pos = MazeCanvasGeometry.pointToCell(offsetX + gridWidth + 1.0, height / 2.0, width, height, rows, cols);
            assertNull(pos);
            assertFalse(MazeCanvasGeometry.isWithinGridBounds(offsetX + gridWidth + 1.0, height / 2.0, width, height, rows, cols));
        }

        @Test
        @DisplayName("Clicking top margin outside grid returns null")
        void clickTopMarginReturnsNull() {
            double cellSize = MazeCanvasGeometry.computeCellSize(width, height, rows, cols);
            double offsetY = MazeCanvasGeometry.computeOffsetY(height, rows, cellSize);

            Position pos = MazeCanvasGeometry.pointToCell(width / 2.0, offsetY - 1.0, width, height, rows, cols);
            assertNull(pos);
        }

        @Test
        @DisplayName("Clicking bottom margin outside grid returns null")
        void clickBottomMarginReturnsNull() {
            double cellSize = MazeCanvasGeometry.computeCellSize(width, height, rows, cols);
            double offsetY = MazeCanvasGeometry.computeOffsetY(height, rows, cellSize);
            double gridHeight = rows * cellSize;

            Position pos = MazeCanvasGeometry.pointToCell(width / 2.0, offsetY + gridHeight + 1.0, width, height, rows, cols);
            assertNull(pos);
        }

        @Test
        @DisplayName("Negative screen coordinates return null")
        void negativeCoordinatesReturnNull() {
            assertNull(MazeCanvasGeometry.pointToCell(-10.0, 50.0, width, height, rows, cols));
            assertNull(MazeCanvasGeometry.pointToCell(50.0, -10.0, width, height, rows, cols));
        }
    }
}
