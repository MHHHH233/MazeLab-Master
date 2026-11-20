package com.mazelab.view;

import com.mazelab.model.Position;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("MazeCanvas Static Helpers & Color Token Integrity")
class MazeCanvasTest {

    @Test
    @DisplayName("Color tokens strictly match DESIGN.md color palette")
    void colorTokensMatchDesignSystem() {
        assertEquals(Color.web("#04070a"), MazeCanvas.COLOR_ABYSS, "Abyss canvas background mismatch");
        assertEquals(Color.web("#0f1214"), MazeCanvas.COLOR_OBSIDIAN, "Obsidian wall background mismatch");
        assertEquals(Color.web("#1a1d1f"), MazeCanvas.COLOR_CHARCOAL, "Charcoal border mismatch");
        assertEquals(Color.web("#33ffac"), MazeCanvas.COLOR_START, "Start node green mismatch");
        assertEquals(Color.web("#ff2ad4"), MazeCanvas.COLOR_GOAL, "Goal node magenta mismatch");
        assertEquals(Color.web("#16c4ff"), MazeCanvas.COLOR_FRONTIER, "Frontier cyan mismatch");
        assertEquals(Color.web("#1a2634"), MazeCanvas.COLOR_EXPLORED, "Explored deep slate mismatch");
        assertEquals(Color.web("#ff6314"), MazeCanvas.COLOR_PATH, "Final path signal orange mismatch");
    }

    @Test
    @DisplayName("MazeCanvas delegates computeCellSize accurately")
    void delegateComputeCellSize() {
        double size = MazeCanvas.computeCellSize(930.0, 620.0, 31, 31);
        assertEquals(20.0, size);
    }

    @Test
    @DisplayName("MazeCanvas delegates computeOffsetX and computeOffsetY accurately")
    void delegateComputeOffsets() {
        double offsetX = MazeCanvas.computeOffsetX(1000.0, 31, 20.0);
        double offsetY = MazeCanvas.computeOffsetY(700.0, 31, 20.0);

        assertEquals(190.0, offsetX); // floor((1000 - 620) / 2) = 190.0
        assertEquals(40.0, offsetY);  // floor((700 - 620) / 2) = 40.0

        double[] offsets = MazeCanvas.computeOffsets(1000.0, 700.0, 31, 31, 20.0);
        assertArrayEquals(new double[]{190.0, 40.0}, offsets);
    }

    @Test
    @DisplayName("MazeCanvas delegates cellToScreenX and cellToScreenY accurately")
    void delegateCellToScreen() {
        assertEquals(290.0, MazeCanvas.cellToScreenX(5, 20.0, 190.0));
        assertEquals(140.0, MazeCanvas.cellToScreenY(5, 20.0, 40.0));
    }

    @Test
    @DisplayName("MazeCanvas delegates pointToCell accurately")
    void delegatePointToCell() {
        // At 1000x700 with 31x31 grid, cellSize = 22.0, offsetX = 159.0, offsetY = 9.0
        // Cell (5, 5) center is at x = 159 + 5*22 + 11 = 280.0, y = 9 + 5*22 + 11 = 130.0
        Position pos = MazeCanvas.pointToCell(280.0, 130.0, 1000.0, 700.0, 31, 31);
        assertNotNull(pos);
        assertEquals(new Position(5, 5), pos);

        // Outside grid bounds returns null
        assertNull(MazeCanvas.pointToCell(10.0, 10.0, 1000.0, 700.0, 31, 31));
    }
}
