package com.mazelab.view;

import com.mazelab.JavaFxTestSupport;
import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.DepthFirstSearch;
import com.mazelab.solver.SearchResult;
import javafx.scene.chart.BarChart;
import javafx.scene.control.TableView;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Comparison Dashboard & Metrics Visualization")
class ComparisonDashboardTest {

    @BeforeAll
    static void initJavaFx() {
        JavaFxTestSupport.ensurePlatformInitialized();
    }

    @Nested
    @DisplayName("ComparisonMetricRow Model Tests")
    class MetricRowTests {

        @Test
        @DisplayName("Constructs from SearchResult accurately with formatting")
        void constructsFromSearchResult() {
            Maze maze = new RandomizedDfsGenerator().generate(15, 15, 42L);
            SearchResult result = new BreadthFirstSearch().solve(maze);

            ComparisonMetricRow row = new ComparisonMetricRow(AlgorithmType.BFS, result);
            assertEquals("Breadth-First Search", row.getAlgorithmName());
            assertEquals("SOLVED", row.getStatus());
            assertEquals(result.getPathLength(), row.getPathLength());
            assertEquals(result.exploredCount(), row.getExploredCount());
            assertEquals(result.frontierCount(), row.getFrontierCount());
            assertEquals(result.getDurationMillis(), row.getDurationMillis(), 0.001);
            assertTrue(row.getFormattedDuration().contains("ms"));
        }

        @Test
        @DisplayName("Handles null result with safe defaults")
        void handlesNullResultSafely() {
            ComparisonMetricRow row = new ComparisonMetricRow(AlgorithmType.ASTAR, null);
            assertEquals("A* Search", row.getAlgorithmName());
            assertEquals("NOT RUN", row.getStatus());
            assertEquals(0, row.getPathLength());
            assertEquals(0, row.getExploredCount());
            assertEquals(0, row.getFrontierCount());
            assertEquals(0.0, row.getDurationMillis());
        }

        @Test
        @DisplayName("Direct constructor initializes all fields")
        void directConstructor() {
            ComparisonMetricRow row = new ComparisonMetricRow("DFS", "NO PATH", 0, 50, 20, 1.25);
            assertEquals("DFS", row.getAlgorithmName());
            assertEquals("NO PATH", row.getStatus());
            assertEquals(0, row.getPathLength());
            assertEquals(50, row.getExploredCount());
            assertEquals(20, row.getFrontierCount());
            assertEquals(1.25, row.getDurationMillis(), 0.001);
            assertEquals("1.250 ms", row.getFormattedDuration());
        }
    }

    @Nested
    @DisplayName("ComparisonChartView Component Tests")
    class ChartViewComponentTests {

        @Test
        @DisplayName("The comparison leads with path length, the BFS baseline, and explored cells")
        void tableLeadsWithPathAndSearchEffort() {
            TableView<ComparisonMetricRow> table = ComparisonChartView.createMetricsTable();
            assertNotNull(table);
            assertEquals(7, table.getColumns().size());

            assertEquals("ALGORITHM", table.getColumns().get(0).getText());
            assertEquals("PATH LENGTH", table.getColumns().get(1).getText());
            assertEquals("VS BFS", table.getColumns().get(2).getText());
            assertEquals("EXPLORED", table.getColumns().get(3).getText());
            assertEquals("TIME", table.getColumns().get(6).getText());
        }

        @Test
        @DisplayName("createExploredChart and createDurationChart are non-animated and styled")
        void chartsConfiguredProperly() {
            BarChart<String, Number> explored = ComparisonChartView.createExploredChart();
            assertNotNull(explored);
            assertFalse(explored.getAnimated());
            assertFalse(explored.isLegendVisible());

            BarChart<String, Number> duration = ComparisonChartView.createDurationChart();
            assertNotNull(duration);
            assertFalse(duration.getAnimated());
            assertFalse(duration.isLegendVisible());
        }

        @Test
        @DisplayName("Color mapping strictly matches DESIGN.md tokens")
        void colorMappingStrictlyMatchesDesignTokens() {
            assertEquals("#5b76ff", ComparisonChartView.COLOR_BFS, "BFS must match Node Violet (#5b76ff)");
            assertEquals("#ff2ad4", ComparisonChartView.COLOR_DFS, "DFS must match Node Magenta (#ff2ad4)");
            assertEquals("#16c4ff", ComparisonChartView.COLOR_ASTAR, "A* must match Node Cyan (#16c4ff)");

            assertEquals("#5b76ff", ComparisonChartView.getAlgorithmColor(AlgorithmType.BFS));
            assertEquals("#ff2ad4", ComparisonChartView.getAlgorithmColor(AlgorithmType.DFS));
            assertEquals("#16c4ff", ComparisonChartView.getAlgorithmColor(AlgorithmType.ASTAR));
        }

        @Test
        @DisplayName("updateResults populates table and chart series across BFS, DFS, and A*")
        void updateResultsPopulatesData() {
            Maze maze = new RandomizedDfsGenerator().generate(15, 15, 123L);

            Map<AlgorithmType, SearchResult> results = new LinkedHashMap<>();
            results.put(AlgorithmType.BFS, new BreadthFirstSearch().solve(maze));
            results.put(AlgorithmType.DFS, new DepthFirstSearch().solve(maze));
            results.put(AlgorithmType.ASTAR, new AStarSearch().solve(maze));

            ComparisonChartView view = new ComparisonChartView();
            view.updateResults(results);

            // Verify Table Data
            assertEquals(3, view.getTableData().size());
            assertEquals("Breadth-First Search", view.getTableData().get(0).getAlgorithmName());
            assertEquals("Depth-First Search", view.getTableData().get(1).getAlgorithmName());
            assertEquals("A* Search", view.getTableData().get(2).getAlgorithmName());

            // Verify Explored Chart Series Data
            assertEquals(3, view.getExploredSeries().getData().size());
            assertEquals("BFS", view.getExploredSeries().getData().get(0).getXValue());
            assertEquals("DFS", view.getExploredSeries().getData().get(1).getXValue());
            assertEquals("A*", view.getExploredSeries().getData().get(2).getXValue());

            // Verify Duration Chart Series Data
            assertEquals(3, view.getDurationSeries().getData().size());
            assertEquals("BFS", view.getDurationSeries().getData().get(0).getXValue());
            assertEquals("DFS", view.getDurationSeries().getData().get(1).getXValue());
            assertEquals("A*", view.getDurationSeries().getData().get(2).getXValue());
        }

        @Test
        @DisplayName("updateResults with empty or null map clears data safely")
        void updateResultsHandlesEmptySafely() {
            ComparisonChartView view = new ComparisonChartView();
            view.updateResults(null);
            assertTrue(view.getTableData().isEmpty());
            assertTrue(view.getExploredSeries().getData().isEmpty());
            assertTrue(view.getDurationSeries().getData().isEmpty());

            view.updateResults(Map.of());
            assertTrue(view.getTableData().isEmpty());
        }

        @Test
        void comparesOnlySuccessfulPathsAgainstAnAvailableBfsBaseline() {
            Position start = new Position(1, 1);
            Position goal = new Position(1, 2);
            SearchResult bfs = new SearchResult(AlgorithmType.BFS, true, List.of(start, goal), 2, 2, 10, List.of());
            SearchResult dfs = new SearchResult(AlgorithmType.DFS, true,
                    List.of(start, new Position(2, 1), new Position(2, 2), goal), 4, 4, 10, List.of());
            SearchResult noPath = new SearchResult(AlgorithmType.ASTAR, false, List.of(), 1, 1, 10, List.of());
            ComparisonChartView view = new ComparisonChartView();

            view.updateResults(Map.of(AlgorithmType.BFS, bfs, AlgorithmType.DFS, dfs, AlgorithmType.ASTAR, noPath));
            assertEquals(0, view.getTableData().get(0).getMovesVsBfs());
            assertEquals(2, view.getTableData().get(1).getMovesVsBfs());
            assertNull(view.getTableData().get(2).getMovesVsBfs());
            assertNull(view.getTable().getColumns().get(1).getCellData(2));

            view.updateResults(Map.of(AlgorithmType.DFS, dfs));
            assertNull(view.getTableData().get(0).getMovesVsBfs());
            view.updateResults(Map.of(AlgorithmType.BFS,
                    new SearchResult(AlgorithmType.BFS, false, List.of(), 1, 1, 10, List.of())));
            assertNull(view.getTableData().get(0).getMovesVsBfs());
        }
    }
}
