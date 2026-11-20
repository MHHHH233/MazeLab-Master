package com.mazelab.view;

import com.mazelab.JavaFxTestSupport;
import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Tier 5 Adversarial: MazeCanvas Geometry & Coordinate Transform Edge Cases")
public class MazeCanvasAdversarialTest {

    @BeforeAll
    static void initJavaFx() {
        JavaFxTestSupport.ensurePlatformInitialized();
    }

    @Nested
    @DisplayName("Extreme Aspect Ratios & Dimension Proportions")
    class ExtremeAspectRatioTests {

        @Test
        @DisplayName("Extreme wide maze (5x201) on 800x600 viewport preserves aspect and fits within bounds")
        void extremeWideMazePreservesAspect() {
            double w = 800.0;
            double h = 600.0;
            int rows = 5;
            int cols = 201;

            double cellSize = MazeCanvasGeometry.computeCellSize(w, h, rows, cols);
            assertTrue(cellSize >= 1.0, "Cell size must be at least MIN_CELL_SIZE (1.0)");
            assertEquals(3.0, cellSize, "Floor(min(800/201, 600/5)) = floor(min(3.98, 120.0)) = 3.0");

            double offsetX = MazeCanvasGeometry.computeOffsetX(w, cols, cellSize);
            double offsetY = MazeCanvasGeometry.computeOffsetY(h, rows, cellSize);

            assertTrue(offsetX >= 0.0, "OffsetX must be non-negative");
            assertTrue(offsetY >= 0.0, "OffsetY must be non-negative");

            double totalGridW = cols * cellSize; // 201 * 3 = 603
            double totalGridH = rows * cellSize; // 5 * 3 = 15

            assertTrue(offsetX + totalGridW <= w, "Grid width must not exceed viewport width");
            assertTrue(offsetY + totalGridH <= h, "Grid height must not exceed viewport height");
        }

        @Test
        @DisplayName("Extreme tall maze (201x5) on 800x600 viewport preserves aspect and fits within bounds")
        void extremeTallMazePreservesAspect() {
            double w = 800.0;
            double h = 600.0;
            int rows = 201;
            int cols = 5;

            double cellSize = MazeCanvasGeometry.computeCellSize(w, h, rows, cols);
            assertTrue(cellSize >= 1.0, "Cell size must be at least MIN_CELL_SIZE (1.0)");
            assertEquals(2.0, cellSize, "Floor(min(800/5, 600/201)) = floor(min(160.0, 2.985)) = 2.0");

            double offsetX = MazeCanvasGeometry.computeOffsetX(w, cols, cellSize);
            double offsetY = MazeCanvasGeometry.computeOffsetY(h, rows, cellSize);

            assertTrue(offsetX >= 0.0, "OffsetX must be non-negative");
            assertTrue(offsetY >= 0.0, "OffsetY must be non-negative");

            double totalGridW = cols * cellSize; // 5 * 2 = 10
            double totalGridH = rows * cellSize; // 201 * 2 = 402

            assertTrue(offsetX + totalGridW <= w, "Grid width must not exceed viewport width");
            assertTrue(offsetY + totalGridH <= h, "Grid height must not exceed viewport height");
        }

        @Test
        @DisplayName("Extreme square scaling 201x201 and 5x5 calculate integer sizes properly")
        void extremeSquareScaling() {
            double s201 = MazeCanvasGeometry.computeCellSize(800.0, 600.0, 201, 201);
            assertEquals(2.0, s201);

            double s5 = MazeCanvasGeometry.computeCellSize(800.0, 600.0, 5, 5);
            assertEquals(120.0, s5);
        }
    }

    @Nested
    @DisplayName("Zero & Negative Coordinate Edge Cases")
    class ZeroAndNegativeCoordinateTests {

        @ParameterizedTest
        @CsvSource({
                "0.0, 600.0, 10, 10",
                "800.0, 0.0, 10, 10",
                "-100.0, 600.0, 10, 10",
                "800.0, -100.0, 10, 10",
                "800.0, 600.0, 0, 10",
                "800.0, 600.0, 10, 0",
                "800.0, 600.0, -5, 10",
                "800.0, 600.0, 10, -5"
        })
        @DisplayName("computeCellSize returns 0.0 for zero or negative dimensions")
        void zeroOrNegativeCellSize(double w, double h, int rows, int cols) {
            assertEquals(0.0, MazeCanvasGeometry.computeCellSize(w, h, rows, cols));
        }

        @Test
        @DisplayName("Negative screen coordinates always return null from pointToCell")
        void negativeScreenCoordinatesReturnNull() {
            assertNull(MazeCanvasGeometry.pointToCell(-1.0, 50.0, 800.0, 600.0, 20, 20));
            assertNull(MazeCanvasGeometry.pointToCell(50.0, -1.0, 800.0, 600.0, 20, 20));
            assertNull(MazeCanvasGeometry.pointToCell(-100.0, -100.0, 800.0, 600.0, 20, 20));
        }
    }

    @Nested
    @DisplayName("Non-Finite Floating Point Guards (NaN, +Infinity, -Infinity)")
    class NonFiniteFloatingPointTests {

        @Test
        @DisplayName("computeCellSize returns 0.0 when given NaN dimensions")
        void nanDimensionsReturnZeroCellSize() {
            assertEquals(0.0, MazeCanvasGeometry.computeCellSize(Double.NaN, 600.0, 10, 10),
                    "NaN availableWidth must return 0.0");
            assertEquals(0.0, MazeCanvasGeometry.computeCellSize(800.0, Double.NaN, 10, 10),
                    "NaN availableHeight must return 0.0");
            assertEquals(0.0, MazeCanvasGeometry.computeCellSize(Double.NaN, Double.NaN, 10, 10),
                    "NaN dimensions must return 0.0");
        }

        @Test
        @DisplayName("computeCellSize returns 0.0 for Infinite dimensions")
        void infiniteDimensionsReturnZeroCellSize() {
            assertEquals(0.0, MazeCanvasGeometry.computeCellSize(Double.POSITIVE_INFINITY, 600.0, 10, 10));
            assertEquals(0.0, MazeCanvasGeometry.computeCellSize(800.0, Double.POSITIVE_INFINITY, 10, 10));
            assertEquals(0.0, MazeCanvasGeometry.computeCellSize(Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, 10, 10));
            assertEquals(0.0, MazeCanvasGeometry.computeCellSize(Double.NEGATIVE_INFINITY, 600.0, 10, 10));
            assertEquals(0.0, MazeCanvasGeometry.computeCellSize(800.0, Double.NEGATIVE_INFINITY, 10, 10));
        }

        @Test
        @DisplayName("pointToCell returns null when given NaN screen coordinates")
        void nanScreenCoordinatesReturnNull() {
            assertNull(MazeCanvasGeometry.pointToCell(Double.NaN, 100.0, 800.0, 600.0, 10, 10),
                    "NaN screenX must return null");
            assertNull(MazeCanvasGeometry.pointToCell(100.0, Double.NaN, 800.0, 600.0, 10, 10),
                    "NaN screenY must return null");
            assertNull(MazeCanvasGeometry.pointToCell(Double.NaN, Double.NaN, 800.0, 600.0, 10, 10),
                    "NaN (x, y) must return null");
        }

        @Test
        @DisplayName("pointToCell returns null when given Infinite screen coordinates")
        void infiniteScreenCoordinatesReturnNull() {
            assertNull(MazeCanvasGeometry.pointToCell(Double.POSITIVE_INFINITY, 100.0, 800.0, 600.0, 10, 10));
            assertNull(MazeCanvasGeometry.pointToCell(100.0, Double.POSITIVE_INFINITY, 800.0, 600.0, 10, 10));
            assertNull(MazeCanvasGeometry.pointToCell(Double.NEGATIVE_INFINITY, 100.0, 800.0, 600.0, 10, 10));
            assertNull(MazeCanvasGeometry.pointToCell(100.0, Double.NEGATIVE_INFINITY, 800.0, 600.0, 10, 10));
        }

        @Test
        @DisplayName("computeOffsetX and computeOffsetY return 0.0 on non-finite inputs")
        void offsetsReturnZeroOnNonFiniteInputs() {
            assertEquals(0.0, MazeCanvasGeometry.computeOffsetX(Double.NaN, 10, 20.0));
            assertEquals(0.0, MazeCanvasGeometry.computeOffsetX(800.0, 10, Double.NaN));
            assertEquals(0.0, MazeCanvasGeometry.computeOffsetX(Double.POSITIVE_INFINITY, 10, 20.0));
            assertEquals(0.0, MazeCanvasGeometry.computeOffsetY(Double.NaN, 10, 20.0));
            assertEquals(0.0, MazeCanvasGeometry.computeOffsetY(600.0, 10, Double.NaN));
            assertEquals(0.0, MazeCanvasGeometry.computeOffsetY(Double.POSITIVE_INFINITY, 10, 20.0));
        }
    }

    @Nested
    @DisplayName("MazeCanvas Component Lifecycle & Rendering Edge Cases")
    class MazeCanvasComponentTests {

        @Test
        @DisplayName("MazeCanvas renders 5x201 and 201x5 mazes without throwing exceptions")
        void rendersExtremeDimensionsSafely() {
            MazeCanvas canvas = new MazeCanvas(800, 600);

            Maze wideMaze = new RandomizedDfsGenerator().generate(5, 201, 101L);
            assertDoesNotThrow(() -> canvas.renderMaze(wideMaze));
            assertTrue(canvas.getCurrentCellSize() >= 1.0);

            Maze tallMaze = new RandomizedDfsGenerator().generate(201, 5, 202L);
            assertDoesNotThrow(() -> canvas.renderMaze(tallMaze));
            assertTrue(canvas.getCurrentCellSize() >= 1.0);
        }

        @Test
        @DisplayName("MazeCanvas handles dynamic resize to zero and extreme viewport dimensions")
        void handlesExtremeResizesSafely() {
            MazeCanvas canvas = new MazeCanvas(400, 400);
            Maze maze = new RandomizedDfsGenerator().generate(15, 15, 42L);
            canvas.renderMaze(maze);

            assertDoesNotThrow(() -> canvas.resize(0.0, 0.0));
            assertEquals(0.0, canvas.getCurrentCellSize());

            assertDoesNotThrow(() -> canvas.resize(2000.0, 50.0));
            assertTrue(canvas.getCurrentCellSize() >= 1.0);

            assertDoesNotThrow(() -> canvas.resize(50.0, 2000.0));
            assertTrue(canvas.getCurrentCellSize() >= 1.0);
        }
    }
}
