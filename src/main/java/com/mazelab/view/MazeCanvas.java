package com.mazelab.view;

import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * High-performance JavaFX Canvas renderer for MazeLab.
 * Renders mazes, search progression overlays (frontier, explored), start/goal nodes,
 * and final paths with dynamic aspect-preserving scaling and integer pixel alignment.
 *
 * Implements the Axelar dark command-center color hierarchy defined in DESIGN.md.
 */
public class MazeCanvas extends Canvas {

    // DESIGN.md Color Tokens
    public static final Color COLOR_ABYSS = Color.web("#04070a");       // Canvas background / open passage
    public static final Color COLOR_OBSIDIAN = Color.web("#0f1214");    // Wall fill
    public static final Color COLOR_CHARCOAL = Color.web("#1a1d1f");    // Subtle wall grid border
    public static final Color COLOR_START = Color.web("#33ffac");       // Node Green (Start Node)
    public static final Color COLOR_GOAL = Color.web("#ff2ad4");        // Node Magenta (Goal Node)
    public static final Color COLOR_FRONTIER = Color.web("#16c4ff");    // Node Cyan (Frontier nodes)
    public static final Color COLOR_EXPLORED = Color.web("#1a2634");    // Deep Slate (Explored nodes)
    public static final Color COLOR_PATH = Color.web("#ff6314");        // Signal Orange (Final path)

    private Maze currentMaze;
    private Position start;
    private Position goal;

    private final Set<Position> frontierCells = new LinkedHashSet<>();
    private final Set<Position> exploredCells = new LinkedHashSet<>();
    private final List<Position> finalPath = new ArrayList<>();

    private boolean heatmapMode = false;

    // Cached layout geometry
    private double currentCellSize = 0.0;
    private double currentOffsetX = 0.0;
    private double currentOffsetY = 0.0;

    /**
     * Default constructor creating a resizable MazeCanvas with initial dimensions.
     */
    public MazeCanvas() {
        this(800.0, 600.0);
    }

    /**
     * Constructs a MazeCanvas with explicit initial dimensions.
     *
     * @param width  initial canvas width
     * @param height initial canvas height
     */
    public MazeCanvas(double width, double height) {
        super(width, height);

        widthProperty().addListener((obs, oldVal, newVal) -> redraw());
        heightProperty().addListener((obs, oldVal, newVal) -> redraw());
    }

    @Override
    public boolean isResizable() {
        return true;
    }

    @Override
    public double prefWidth(double height) {
        return getWidth();
    }

    @Override
    public double prefHeight(double width) {
        return getHeight();
    }

    @Override
    public double minWidth(double height) {
        return 50.0;
    }

    @Override
    public double minHeight(double width) {
        return 50.0;
    }

    @Override
    public double maxWidth(double height) {
        return Double.MAX_VALUE;
    }

    @Override
    public double maxHeight(double width) {
        return Double.MAX_VALUE;
    }

    @Override
    public void resize(double width, double height) {
        super.setWidth(width);
        super.setHeight(height);
        redraw();
    }

    /**
     * Renders a new Maze snapshot, resetting prior search overlays.
     *
     * @param maze the maze to render, or null to clear
     */
    public void renderMaze(Maze maze) {
        this.currentMaze = maze;
        this.frontierCells.clear();
        this.exploredCells.clear();
        this.finalPath.clear();

        if (maze != null) {
            this.start = maze.getStart();
            this.goal = maze.getGoal();
        } else {
            this.start = null;
            this.goal = null;
        }

        redraw();
    }

    /**
     * Overrides start and goal positions on the current maze.
     *
     * @param start custom start position
     * @param goal  custom goal position
     */
    public void setStartAndGoal(Position start, Position goal) {
        this.start = start;
        this.goal = goal;
        redraw();
    }

    /**
     * Marks a cell as discovered in the search frontier.
     *
     * @param p position to mark
     */
    public void markFrontier(Position p) {
        if (p == null || currentMaze == null) {
            return;
        }
        frontierCells.add(p);
        if (shouldDrawIncremental(p)) {
            drawSingleCell(p, COLOR_FRONTIER);
        }
    }

    /**
     * Marks a collection of cells as discovered in the search frontier.
     *
     * @param points collection of positions
     */
    public void markFrontier(Collection<Position> points) {
        if (points == null) {
            return;
        }
        for (Position p : points) {
            markFrontier(p);
        }
    }

    /**
     * Marks a cell as explored (expanded by the search algorithm).
     * Removes the cell from frontier if present.
     *
     * @param p position to mark
     */
    public void markExplored(Position p) {
        if (p == null || currentMaze == null) {
            return;
        }
        frontierCells.remove(p);
        exploredCells.add(p);
        if (shouldDrawIncremental(p)) {
            drawSingleCell(p, COLOR_EXPLORED);
        }
    }

    /**
     * Marks a collection of cells as explored.
     *
     * @param points collection of positions
     */
    public void markExplored(Collection<Position> points) {
        if (points == null) {
            return;
        }
        for (Position p : points) {
            markExplored(p);
        }
    }

    /**
     * Draws the final solved path on top of the search visualization.
     *
     * @param path ordered list of positions forming the path
     */
    public void drawPath(List<Position> path) {
        this.finalPath.clear();
        if (path != null) {
            this.finalPath.addAll(path);
            for (Position p : finalPath) {
                if (shouldDrawIncremental(p)) {
                    drawSingleCell(p, COLOR_PATH);
                }
            }
        }
    }

    /**
     * Clears frontier, explored, and path overlays, restoring the clean base maze.
     */
    public void clearOverlay() {
        this.frontierCells.clear();
        this.exploredCells.clear();
        this.finalPath.clear();
        redraw();
    }

    /**
     * Redraws the complete canvas state: background, maze grid, overlays, start, and goal.
     */
    public void redraw() {
        GraphicsContext gc = getGraphicsContext2D();
        double w = getWidth();
        double h = getHeight();

        // 1. Clear full canvas surface to Abyss (#04070a)
        gc.setFill(COLOR_ABYSS);
        gc.fillRect(0, 0, w, h);

        if (currentMaze == null) {
            currentCellSize = 0.0;
            currentOffsetX = 0.0;
            currentOffsetY = 0.0;
            return;
        }

        int rows = currentMaze.getRows();
        int cols = currentMaze.getCols();

        currentCellSize = MazeCanvasGeometry.computeCellSize(w, h, rows, cols);
        currentOffsetX = MazeCanvasGeometry.computeOffsetX(w, cols, currentCellSize);
        currentOffsetY = MazeCanvasGeometry.computeOffsetY(h, rows, currentCellSize);

        if (currentCellSize <= 0) {
            return;
        }

        // 2. Render base maze walls and passages
        boolean drawBorders = currentCellSize >= 6.0;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                double x = currentOffsetX + c * currentCellSize;
                double y = currentOffsetY + r * currentCellSize;

                if (currentMaze.isWall(r, c)) {
                    gc.setFill(COLOR_OBSIDIAN);
                    gc.fillRect(x, y, currentCellSize, currentCellSize);
                    if (drawBorders) {
                        gc.setStroke(COLOR_CHARCOAL);
                        gc.setLineWidth(1.0);
                        gc.strokeRect(x + 0.5, y + 0.5, currentCellSize - 1.0, currentCellSize - 1.0);
                    }
                } else {
                    gc.setFill(COLOR_ABYSS);
                    gc.fillRect(x, y, currentCellSize, currentCellSize);
                }
            }
        }

        // 3. Render Explored overlay
        int totalExplored = exploredCells.size();
        int stepIdx = 0;
        for (Position p : exploredCells) {
            if (shouldDrawIncremental(p)) {
                double x = currentOffsetX + p.col() * currentCellSize;
                double y = currentOffsetY + p.row() * currentCellSize;
                if (heatmapMode && totalExplored > 1) {
                    double t = (double) stepIdx / (totalExplored - 1);
                    gc.setFill(getHeatmapColor(t));
                } else {
                    gc.setFill(COLOR_EXPLORED);
                }
                gc.fillRect(x, y, currentCellSize, currentCellSize);
            }
            stepIdx++;
        }

        // 4. Render Frontier overlay
        for (Position p : frontierCells) {
            if (shouldDrawIncremental(p)) {
                double x = currentOffsetX + p.col() * currentCellSize;
                double y = currentOffsetY + p.row() * currentCellSize;
                gc.setFill(COLOR_FRONTIER);
                gc.fillRect(x, y, currentCellSize, currentCellSize);
            }
        }

        // 5. Render Final Path overlay
        for (Position p : finalPath) {
            if (shouldDrawIncremental(p)) {
                double x = currentOffsetX + p.col() * currentCellSize;
                double y = currentOffsetY + p.row() * currentCellSize;
                gc.setFill(COLOR_PATH);
                gc.fillRect(x, y, currentCellSize, currentCellSize);
            }
        }

        // 6. Render Start and Goal nodes (high visual priority)
        if (start != null && currentMaze.isInBounds(start)) {
            drawEndpointNode(gc, start, COLOR_START, "S");
        }
        if (goal != null && currentMaze.isInBounds(goal)) {
            drawEndpointNode(gc, goal, COLOR_GOAL, "G");
        }
    }

    private boolean shouldDrawIncremental(Position p) {
        return !Objects.equals(p, start) && !Objects.equals(p, goal);
    }

    private void drawSingleCell(Position p, Color color) {
        if (currentCellSize <= 0) {
            return;
        }
        GraphicsContext gc = getGraphicsContext2D();
        double x = currentOffsetX + p.col() * currentCellSize;
        double y = currentOffsetY + p.row() * currentCellSize;
        gc.setFill(color);
        gc.fillRect(x, y, currentCellSize, currentCellSize);
    }

    private void drawEndpointNode(GraphicsContext gc, Position p, Color color, String label) {
        double x = currentOffsetX + p.col() * currentCellSize;
        double y = currentOffsetY + p.row() * currentCellSize;

        gc.setFill(color);
        gc.fillRect(x, y, currentCellSize, currentCellSize);

        // Render legible text indicator on larger cell sizes
        if (currentCellSize >= 12.0) {
            gc.setFill(Color.web("#04070a"));
            double fontSize = Math.max(9.0, currentCellSize * 0.55);
            gc.setFont(Font.font("Consolas", FontWeight.BOLD, fontSize));
            gc.setTextAlign(TextAlignment.CENTER);
            gc.setTextBaseline(VPos.CENTER);
            gc.fillText(label, x + currentCellSize / 2.0, y + currentCellSize / 2.0);
        }
    }

    /**
     * Maps normalized progress factor [0.0, 1.0] to a high-contrast heatmap color:
     * Deep Violet -> Electric Cyan -> Mint Green -> Golden Amber.
     */
    public static Color getHeatmapColor(double t) {
        t = Math.max(0.0, Math.min(1.0, t));
        if (t < 0.33) {
            double sub = t / 0.33;
            return Color.color(
                    0.25 + sub * (0.05 - 0.25),
                    0.10 + sub * (0.75 - 0.10),
                    0.60 + sub * (1.00 - 0.60)
            );
        } else if (t < 0.66) {
            double sub = (t - 0.33) / 0.33;
            return Color.color(
                    0.05 + sub * (0.00 - 0.05),
                    0.75 + sub * (0.95 - 0.75),
                    1.00 + sub * (0.60 - 1.00)
            );
        } else {
            double sub = (t - 0.66) / 0.34;
            return Color.color(
                    0.00 + sub * (1.00 - 0.00),
                    0.95 + sub * (0.65 - 0.95),
                    0.60 + sub * (0.15 - 0.60)
            );
        }
    }

    /**
     * Translates screen canvas coordinates (mouse click) to logical cell Position.
     *
     * @param screenX x coordinate on canvas
     * @param screenY y coordinate on canvas
     * @return Position or null if outside maze grid or canvas has no maze
     */
    public Position screenToCell(double screenX, double screenY) {
        if (currentMaze == null) {
            return null;
        }
        return MazeCanvasGeometry.pointToCell(screenX, screenY, getWidth(), getHeight(), currentMaze.getRows(), currentMaze.getCols());
    }

    /**
     * Dynamically updates a cell's type and re-renders the canvas.
     */
    public void updateCell(int row, int col, CellType type) {
        if (currentMaze == null) return;
        this.currentMaze = currentMaze.withCell(row, col, type);
        redraw();
    }

    /**
     * Dynamically relocates the Start position to a new open cell and re-renders.
     */
    public void updateStart(Position newStart) {
        if (currentMaze == null || newStart == null) return;
        this.currentMaze = currentMaze.withStartAndGoal(newStart, this.goal);
        this.start = newStart;
        redraw();
    }

    /**
     * Dynamically relocates the Goal position to a new open cell and re-renders.
     */
    public void updateGoal(Position newGoal) {
        if (currentMaze == null || newGoal == null) return;
        this.currentMaze = currentMaze.withStartAndGoal(this.start, newGoal);
        this.goal = newGoal;
        redraw();
    }

    public boolean isHeatmapMode() {
        return heatmapMode;
    }

    public void setHeatmapMode(boolean heatmapMode) {
        this.heatmapMode = heatmapMode;
        redraw();
    }

    // --- Delegate Calculation Helpers (Convenience Static API) ---

    public static double computeCellSize(double availableWidth, double availableHeight, int rows, int cols) {
        return MazeCanvasGeometry.computeCellSize(availableWidth, availableHeight, rows, cols);
    }

    public static double computeOffsetX(double availableWidth, int cols, double cellSize) {
        return MazeCanvasGeometry.computeOffsetX(availableWidth, cols, cellSize);
    }

    public static double computeOffsetY(double availableHeight, int rows, double cellSize) {
        return MazeCanvasGeometry.computeOffsetY(availableHeight, rows, cellSize);
    }

    public static double[] computeOffsets(double availableWidth, double availableHeight, int rows, int cols, double cellSize) {
        return MazeCanvasGeometry.computeOffsets(availableWidth, availableHeight, rows, cols, cellSize);
    }

    public static Position pointToCell(double screenX, double screenY, double availableWidth, double availableHeight, int rows, int cols) {
        return MazeCanvasGeometry.pointToCell(screenX, screenY, availableWidth, availableHeight, rows, cols);
    }

    public static double cellToScreenX(int col, double cellSize, double offsetX) {
        return MazeCanvasGeometry.cellToScreenX(col, cellSize, offsetX);
    }

    public static double cellToScreenY(int row, double cellSize, double offsetY) {
        return MazeCanvasGeometry.cellToScreenY(row, cellSize, offsetY);
    }

    // --- Accessors for Testing & Inspection ---

    public Maze getCurrentMaze() {
        return currentMaze;
    }

    public Position getStart() {
        return start;
    }

    public Position getGoal() {
        return goal;
    }

    public Set<Position> getFrontierCells() {
        return Collections.unmodifiableSet(frontierCells);
    }

    public Set<Position> getExploredCells() {
        return Collections.unmodifiableSet(exploredCells);
    }

    public List<Position> getFinalPath() {
        return Collections.unmodifiableList(finalPath);
    }

    public double getCurrentCellSize() {
        return currentCellSize;
    }

    public double getCurrentOffsetX() {
        return currentOffsetX;
    }

    public double getCurrentOffsetY() {
        return currentOffsetY;
    }
}
