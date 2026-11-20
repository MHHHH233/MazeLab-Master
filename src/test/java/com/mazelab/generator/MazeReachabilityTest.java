package com.mazelab.generator;

import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Feature F3: Guaranteed Start/Goal Reachability & Connectivity Tests")
class MazeReachabilityTest {

    private final RandomizedDfsGenerator generator = new RandomizedDfsGenerator();

    /**
     * Helper to perform BFS flood fill traversal on passable open neighbors.
     */
    private Set<Position> bfsFloodFill(Maze maze, Position start) {
        Set<Position> visited = new HashSet<>();
        Queue<Position> queue = new ArrayDeque<>();
        visited.add(start);
        queue.add(start);

        while (!queue.isEmpty()) {
            Position current = queue.poll();
            for (Position neighbor : maze.getPassableNeighbors(current)) {
                if (visited.add(neighbor)) {
                    queue.add(neighbor);
                }
            }
        }
        return visited;
    }

    /**
     * Helper to count the total OPEN tiles in the physical maze grid.
     */
    private int countTotalOpenCells(Maze maze) {
        int count = 0;
        for (int r = 0; r < maze.getRows(); r++) {
            for (int c = 0; c < maze.getCols(); c++) {
                if (maze.isOpen(r, c)) {
                    count++;
                }
            }
        }
        return count;
    }

    /**
     * Helper to reconstruct shortest path via BFS backpointers.
     */
    private List<Position> findPath(Maze maze, Position start, Position goal) {
        if (start.equals(goal)) {
            return List.of(start);
        }

        Map<Position, Position> parentMap = new HashMap<>();
        Queue<Position> queue = new ArrayDeque<>();
        queue.add(start);
        parentMap.put(start, null);

        boolean found = false;
        while (!queue.isEmpty()) {
            Position current = queue.poll();
            if (current.equals(goal)) {
                found = true;
                break;
            }
            for (Position neighbor : maze.getPassableNeighbors(current)) {
                if (!parentMap.containsKey(neighbor)) {
                    parentMap.put(neighbor, current);
                    queue.add(neighbor);
                }
            }
        }

        if (!found) {
            return List.of();
        }

        List<Position> path = new ArrayList<>();
        Position step = goal;
        while (step != null) {
            path.add(step);
            step = parentMap.get(step);
        }
        Collections.reverse(path);
        return path;
    }

    @ParameterizedTest(name = "Seed {0}: Start to goal is reachable")
    @Tag("tier1")
    @ValueSource(longs = {1L, 42L, 999L, 123456L, 987654321L})
    @DisplayName("F3-T1-01: Start and goal are guaranteed reachable across multiple seeds")
    void testGuaranteedStartToGoalPathAcrossSeeds(long seed) {
        Maze maze = generator.generate(25, 25, seed);
        Set<Position> visited = bfsFloodFill(maze, maze.getStart());

        assertTrue(visited.contains(maze.getGoal()),
                "Goal " + maze.getGoal() + " must be reached from start " + maze.getStart() + " with seed " + seed);
    }

    @Test
    @Tag("tier1")
    @DisplayName("F3-T1-02: 100% of OPEN cells in the maze are reachable from start (no isolated pockets)")
    void testSpanningTreeTotalOpenCellReachability() {
        int rows = 31;
        int cols = 31;
        Maze maze = generator.generate(rows, cols, 12345L);

        int totalOpenCells = countTotalOpenCells(maze);
        assertTrue(totalOpenCells > 0, "Generated maze must contain open cells");

        Set<Position> visited = bfsFloodFill(maze, maze.getStart());

        assertEquals(totalOpenCells, visited.size(),
                "Every OPEN cell must belong to the connected component reachable from start");
        assertTrue(visited.contains(maze.getGoal()), "Goal must be reached");
    }

    @Test
    @Tag("tier1")
    @DisplayName("F3-T1-03: Every logical cell (2r+1, 2c+1) is visited in BFS traversal")
    void testAllLogicalCellsIncludedInReachability() {
        int rows = 21;
        int cols = 21;
        Maze maze = generator.generate(rows, cols, 77777L);

        Set<Position> visited = bfsFloodFill(maze, maze.getStart());

        int logicalRows = (rows - 1) / 2;
        int logicalCols = (cols - 1) / 2;

        for (int r = 0; r < logicalRows; r++) {
            for (int c = 0; c < logicalCols; c++) {
                Position logicalPos = new Position(2 * r + 1, 2 * c + 1);
                assertTrue(visited.contains(logicalPos),
                        "Logical cell " + logicalPos + " must be visited in reachability traversal");
            }
        }
    }

    @ParameterizedTest(name = "Grid ({0}x{1}) maintains tree passage invariant")
    @Tag("tier1")
    @CsvSource({"15, 15", "21, 31", "31, 21", "35, 35"})
    @DisplayName("F3-T1-04: Open passages form a perfect tree with zero cycles")
    void testAcyclicTreePassageCount(int rows, int cols) {
        Maze maze = generator.generate(rows, cols, 88888L);

        int logicalRows = (rows - 1) / 2;
        int logicalCols = (cols - 1) / 2;
        int numNodes = logicalRows * logicalCols;

        // In a spanning tree of N nodes, number of edges is N - 1.
        // On a tile grid:
        // - N tiles are the logical cell nodes
        // - (N - 1) tiles are the carved intervening walls representing tree edges
        // Total OPEN tiles must be exactly N + (N - 1) = 2N - 1.
        int expectedOpenTiles = 2 * numNodes - 1;
        int actualOpenTiles = countTotalOpenCells(maze);

        assertEquals(expectedOpenTiles, actualOpenTiles,
                "Acyclic spanning tree must contain exactly 2N - 1 open tiles for " + numNodes + " logical nodes");
    }

    @Test
    @Tag("tier1")
    @DisplayName("F3-T1-05: Any two open cells chosen in the generated maze are mutually connected")
    void testArbitraryOpenCellMutualReachability() {
        Maze maze = generator.generate(25, 25, 77L);

        List<Position> openCells = new ArrayList<>();
        for (int r = 0; r < maze.getRows(); r++) {
            for (int c = 0; c < maze.getCols(); c++) {
                if (maze.isOpen(r, c)) {
                    openCells.add(new Position(r, c));
                }
            }
        }
        assertFalse(openCells.isEmpty());

        Random rng = new Random(42L);
        for (int i = 0; i < 10; i++) {
            Position posA = openCells.get(rng.nextInt(openCells.size()));
            Position posB = openCells.get(rng.nextInt(openCells.size()));

            Set<Position> visitedFromA = bfsFloodFill(maze, posA);
            assertTrue(visitedFromA.contains(posB),
                    "Open cell " + posB + " must be reachable from open cell " + posA);
        }
    }

    @Test
    @Tag("tier2")
    @DisplayName("F3-T2-01: In 3x3 maze, start and goal (1, 1) are trivially reachable with 0 moves")
    void testMinimal3x3GridReachability() {
        Maze maze = generator.generate(3, 3, 50L);

        assertEquals(maze.getStart(), maze.getGoal());
        List<Position> path = findPath(maze, maze.getStart(), maze.getGoal());

        assertEquals(1, path.size());
        assertEquals(new Position(1, 1), path.get(0));
    }

    @Test
    @Tag("tier2")
    @DisplayName("F3-T2-02: Highly elongated mazes (3x51 and 51x3) maintain 100% connectivity along narrow corridor")
    void testElongatedNarrowMazeReachability() {
        // Wide corridor (3x51)
        Maze wide = generator.generate(3, 51, 123L);
        Set<Position> visitedWide = bfsFloodFill(wide, wide.getStart());
        int totalOpenWide = countTotalOpenCells(wide);

        assertTrue(visitedWide.contains(wide.getGoal()), "Wide maze goal must be reached");
        assertEquals(totalOpenWide, visitedWide.size(), "Wide maze must have 100% reachability");
        assertEquals(new Position(1, 49), wide.getGoal());

        // Tall corridor (51x3)
        Maze tall = generator.generate(51, 3, 456L);
        Set<Position> visitedTall = bfsFloodFill(tall, tall.getStart());
        int totalOpenTall = countTotalOpenCells(tall);

        assertTrue(visitedTall.contains(tall.getGoal()), "Tall maze goal must be reached");
        assertEquals(totalOpenTall, visitedTall.size(), "Tall maze must have 100% reachability");
        assertEquals(new Position(49, 1), tall.getGoal());
    }

    @Test
    @Tag("tier2")
    @DisplayName("F3-T2-03: Large 101x101 maze (2,500 logical cells) maintains complete spanning tree connectivity")
    void testLargeGridReachability101x101() {
        Maze maze = generator.generate(101, 101, 888L);
        Set<Position> visited = bfsFloodFill(maze, maze.getStart());
        int totalOpenCells = countTotalOpenCells(maze);

        assertTrue(visited.contains(maze.getGoal()), "Goal on 101x101 maze must be reachable");
        assertEquals(totalOpenCells, visited.size(), "100% open cell reachability on 101x101 maze");

        // Verify logical cells
        for (int r = 0; r < 50; r++) {
            for (int c = 0; c < 50; c++) {
                assertTrue(visited.contains(new Position(2 * r + 1, 2 * c + 1)),
                        "Logical cell (" + (2 * r + 1) + ", " + (2 * c + 1) + ") must be visited");
            }
        }
    }

    @Test
    @Tag("tier2")
    @DisplayName("F3-T2-04: Reconstructed path between start and goal has strictly unit-distance orthogonal steps")
    void testPathIsStrictlyOrthogonalAndContiguous() {
        Maze maze = generator.generate(31, 31, 42L);
        List<Position> path = findPath(maze, maze.getStart(), maze.getGoal());

        assertFalse(path.isEmpty(), "Path between start and goal must exist");
        assertEquals(maze.getStart(), path.get(0), "Path must start at maze start");
        assertEquals(maze.getGoal(), path.get(path.size() - 1), "Path must terminate at maze goal");

        for (int i = 0; i < path.size() - 1; i++) {
            Position current = path.get(i);
            Position next = path.get(i + 1);

            assertEquals(1, current.manhattanDistanceTo(next),
                    "Consecutive path steps " + current + " -> " + next + " must have unit Manhattan distance");
            assertTrue(maze.isOpen(current), "Path step " + current + " must be OPEN");
            assertTrue(maze.isOpen(next), "Path step " + next + " must be OPEN");
        }
    }

    @Test
    @Tag("tier2")
    @DisplayName("F3-T2-05: Harness accurately detects unreachable goal when wall barrier is introduced")
    void testNegativeControlDisconnectedMazeDetection() {
        int rows = 7;
        int cols = 7;
        CellType[][] grid = new CellType[rows][cols];

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                // Perimeter walls
                if (r == 0 || r == rows - 1 || c == 0 || c == cols - 1) {
                    grid[r][c] = CellType.WALL;
                } else if (c == 3) {
                    // Solid vertical wall barrier down column 3 separating left (cols 1-2) from right (cols 4-5)
                    grid[r][c] = CellType.WALL;
                } else {
                    grid[r][c] = CellType.OPEN;
                }
            }
        }

        Position start = new Position(1, 1);
        Position goal = new Position(5, 5);

        Maze disconnectedMaze = new Maze(rows, cols, grid, start, goal);

        Set<Position> visited = bfsFloodFill(disconnectedMaze, start);

        // Assert start is visited
        assertTrue(visited.contains(start));
        // Assert goal is NOT reached because of the solid wall barrier at col 3
        assertFalse(visited.contains(goal),
                "Negative control: goal across solid wall barrier must be reported unreachable");
        // Verify path finder also returns empty path
        List<Position> path = findPath(disconnectedMaze, start, goal);
        assertTrue(path.isEmpty(), "No path should exist across disconnected partitions");
    }
}
