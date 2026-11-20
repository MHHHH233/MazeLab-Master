package com.mazelab.solver;

import com.mazelab.controller.MainController;
import com.mazelab.controller.PlaybackController;
import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.generator.ScenarioFactory;
import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.MazeSerialization;
import com.mazelab.model.Position;
import com.mazelab.view.MazeCanvas;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Advanced Solvers, Heuristics & Serialization Test Suite")
class NewSolversAndFeaturesTest {

    @Test
    @DisplayName("DijkstraSearch produces shortest path with exact length parity to BFS")
    void dijkstraShortestPathParityWithBfs() {
        Maze maze = new RandomizedDfsGenerator().generate(25, 25, 777L);
        BreadthFirstSearch bfs = new BreadthFirstSearch();
        DijkstraSearch dijkstra = new DijkstraSearch();

        SearchResult bfsRes = bfs.solve(maze);
        SearchResult dijkstraRes = dijkstra.solve(maze);

        assertTrue(dijkstraRes.pathFound());
        assertEquals(AlgorithmType.DIJKSTRA, dijkstraRes.algorithm());
        assertEquals(bfsRes.getPathLength(), dijkstraRes.getPathLength(),
                "Dijkstra must find optimal shortest path matching BFS");
        assertValidContiguousPath(maze, dijkstraRes.path());
    }

    @Test
    @DisplayName("BidirectionalBfs produces shortest path matching BFS and A*")
    void bidirectionalBfsShortestPathParity() {
        Maze maze = new RandomizedDfsGenerator().generate(25, 25, 12345L);
        BreadthFirstSearch bfs = new BreadthFirstSearch();
        BidirectionalBfs bibfs = new BidirectionalBfs();

        SearchResult bfsRes = bfs.solve(maze);
        SearchResult bibfsRes = bibfs.solve(maze);

        assertTrue(bibfsRes.pathFound());
        assertEquals(AlgorithmType.BIDIRECTIONAL_BFS, bibfsRes.algorithm());
        assertEquals(bfsRes.getPathLength(), bibfsRes.getPathLength(),
                "Bidirectional BFS must produce shortest path matching BFS");
        assertValidContiguousPath(maze, bibfsRes.path());
    }

    @Test
    @DisplayName("GreedyBestFirstSearch finds a valid path on connected mazes")
    void greedyBestFirstFindsValidPath() {
        Maze maze = new RandomizedDfsGenerator().generate(25, 25, 54321L);
        GreedyBestFirstSearch greedy = new GreedyBestFirstSearch();

        SearchResult res = greedy.solve(maze);
        assertTrue(res.pathFound());
        assertEquals(AlgorithmType.GREEDY_BEST_FIRST, res.algorithm());
        assertValidContiguousPath(maze, res.path());
    }

    @Test
    @DisplayName("AStarSearch supports Euclidean and Chebyshev heuristics with valid paths")
    void astarAlternativeHeuristics() {
        Maze maze = new RandomizedDfsGenerator().generate(25, 25, 999L);

        AStarSearch manhattan = new AStarSearch(HeuristicType.MANHATTAN);
        AStarSearch euclidean = new AStarSearch(HeuristicType.EUCLIDEAN);
        AStarSearch chebyshev = new AStarSearch(HeuristicType.CHEBYSHEV);

        SearchResult resM = manhattan.solve(maze);
        SearchResult resE = euclidean.solve(maze);
        SearchResult resC = chebyshev.solve(maze);

        assertTrue(resM.pathFound());
        assertTrue(resE.pathFound());
        assertTrue(resC.pathFound());

        // Admissible heuristics on unit-cost orthogonal grid agree on shortest path length
        assertEquals(resM.getPathLength(), resE.getPathLength());
        assertEquals(resM.getPathLength(), resC.getPathLength());
    }

    @Test
    @DisplayName("MazeSerialization ASCII export and import reproduces exact maze topology")
    void mazeSerializationAsciiRoundTrip() {
        Maze original = new RandomizedDfsGenerator().generate(21, 21, 101L);
        String ascii = MazeSerialization.toAscii(original);

        assertNotNull(ascii);
        assertTrue(ascii.contains("S"), "ASCII must contain Start marker S");
        assertTrue(ascii.contains("G"), "ASCII must contain Goal marker G");

        Maze imported = MazeSerialization.fromAscii(ascii);
        assertEquals(original.getRows(), imported.getRows());
        assertEquals(original.getCols(), imported.getCols());
        assertEquals(original.getStart(), imported.getStart());
        assertEquals(original.getGoal(), imported.getGoal());

        for (int r = 0; r < original.getRows(); r++) {
            for (int c = 0; c < original.getCols(); c++) {
                assertEquals(original.getCellType(r, c), imported.getCellType(r, c),
                        "Mismatch at (" + r + ", " + c + ")");
            }
        }
    }

    @Test
    @DisplayName("Maze withCell and withStartAndGoal non-destructive editing guarantees invariants")
    void mazeNonDestructiveEditingInvariants() {
        Maze base = ScenarioFactory.createOpenArena(15, 15);

        // Edit internal cell
        Maze modified = base.withCell(5, 5, CellType.WALL);
        assertTrue(modified.isWall(5, 5));
        assertTrue(base.isOpen(5, 5), "Original maze must remain immutable");

        // Perimeter edit throws exception
        assertThrows(IllegalArgumentException.class, () -> base.withCell(0, 5, CellType.OPEN));
        assertThrows(IllegalArgumentException.class, () -> base.withCell(14, 5, CellType.OPEN));

        // Start/goal into wall throws exception
        assertThrows(IllegalArgumentException.class, () -> base.withCell(base.getStart().row(), base.getStart().col(), CellType.WALL));
        assertThrows(IllegalArgumentException.class, () -> base.withCell(base.getGoal().row(), base.getGoal().col(), CellType.WALL));

        // Relocate start and goal
        Position newStart = new Position(3, 3);
        Position newGoal = new Position(11, 11);
        Maze relocated = base.withStartAndGoal(newStart, newGoal);
        assertEquals(newStart, relocated.getStart());
        assertEquals(newGoal, relocated.getGoal());
    }

    @Test
    @DisplayName("PlaybackController seekToStep fast forwards and reconstructs playback states")
    void playbackControllerSeekToStep() {
        Maze maze = new RandomizedDfsGenerator().generate(15, 15, 42L);
        SearchResult result = new BreadthFirstSearch().solve(maze);

        PlaybackController controller = new PlaybackController(null);
        controller.setEvents(result.events());

        int total = result.events().size();
        assertTrue(total > 5);

        // Seek to midpoint
        int mid = total / 2;
        controller.seekToStep(mid);
        assertEquals(mid, controller.getCurrentStep());
        assertEquals(PlaybackController.PlaybackState.PAUSED, controller.getState());

        // Seek to beginning
        controller.seekToStep(0);
        assertEquals(0, controller.getCurrentStep());
        assertEquals(PlaybackController.PlaybackState.IDLE, controller.getState());

        // Seek to end
        controller.seekToStep(total);
        assertEquals(total, controller.getCurrentStep());
        assertEquals(PlaybackController.PlaybackState.COMPLETED, controller.getState());
    }

    @Test
    @DisplayName("MazeCanvas getHeatmapColor provides valid continuous color transitions")
    void heatmapColorTransitions() {
        for (double t = 0.0; t <= 1.0; t += 0.05) {
            Color c = MazeCanvas.getHeatmapColor(t);
            assertNotNull(c);
            assertTrue(c.getRed() >= 0.0 && c.getRed() <= 1.0);
            assertTrue(c.getGreen() >= 0.0 && c.getGreen() <= 1.0);
            assertTrue(c.getBlue() >= 0.0 && c.getBlue() <= 1.0);
        }
    }

    @Test
    @DisplayName("MainController createSolver instantiates all 6 supported algorithms")
    void mainControllerFactoryAllAlgorithms() {
        for (AlgorithmType type : AlgorithmType.values()) {
            MazeSolver solver = MainController.createSolver(type);
            assertNotNull(solver);
            assertEquals(type, solver.getAlgorithmType());
        }
    }

    private void assertValidContiguousPath(Maze maze, List<Position> path) {
        assertNotNull(path, "Path must not be null");
        assertFalse(path.isEmpty(), "Path must not be empty");
        for (Position pos : path) {
            assertTrue(maze.isInBounds(pos), "Path position " + pos + " must be in bounds");
            assertTrue(maze.isOpen(pos), "Path position " + pos + " must be OPEN");
        }
        for (int i = 0; i < path.size() - 1; i++) {
            Position current = path.get(i);
            Position next = path.get(i + 1);
            assertEquals(1, current.manhattanDistanceTo(next),
                    "Consecutive path positions must have orthogonal distance 1");
        }
    }
}
