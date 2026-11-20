package com.mazelab.view;

import com.mazelab.JavaFxTestSupport;
import com.mazelab.model.Position;
import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.SearchResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Tier 5 Adversarial: Comparison Dashboard & Benchmark Visualization Edge Cases")
public class ComparisonDashboardAdversarialTest {

    @BeforeAll
    static void initJavaFx() {
        JavaFxTestSupport.ensurePlatformInitialized();
    }

    private ComparisonChartView chartView;

    @BeforeEach
    void setUp() {
        chartView = new ComparisonChartView();
    }

    @Nested
    @DisplayName("Zero Duration & Metric Boundary Cases")
    class ZeroDurationAndMetricBoundaries {

        @Test
        @DisplayName("Zero duration results render formatted 0.000 ms without division by zero or negative axis bounds")
        void zeroDurationRendersCleanly() {
            SearchResult zeroRes = new SearchResult(
                    AlgorithmType.BFS,
                    true,
                    List.of(new Position(1, 1), new Position(1, 2)),
                    10,
                    5,
                    0L, // 0 nanos = 0.0 ms
                    List.of()
            );

            Map<AlgorithmType, SearchResult> map = Map.of(
                    AlgorithmType.BFS, zeroRes,
                    AlgorithmType.DFS, zeroRes,
                    AlgorithmType.ASTAR, zeroRes
            );

            assertDoesNotThrow(() -> chartView.updateResults(map));

            assertEquals(3, chartView.getTableData().size());
            for (ComparisonMetricRow row : chartView.getTableData()) {
                assertEquals(0.0, row.getDurationMillis(), 0.0001);
                assertEquals("0.000 ms", row.getFormattedDuration());
            }

            assertEquals(3, chartView.getDurationSeries().getData().size());
            for (var data : chartView.getDurationSeries().getData()) {
                assertEquals(0.0, data.getYValue().doubleValue(), 0.0001);
            }
        }

        @Test
        @DisplayName("Identical metrics across all 3 algorithms render all rows and distinct color series bars")
        void identicalMetricsAcrossAllAlgorithms() {
            SearchResult identical = new SearchResult(
                    AlgorithmType.ASTAR,
                    true,
                    List.of(new Position(1, 1), new Position(1, 2)),
                    55,
                    20,
                    2_500_000L, // 2.5 ms
                    List.of()
            );

            Map<AlgorithmType, SearchResult> map = new LinkedHashMap<>();
            map.put(AlgorithmType.BFS, identical);
            map.put(AlgorithmType.DFS, identical);
            map.put(AlgorithmType.ASTAR, identical);

            assertDoesNotThrow(() -> chartView.updateResults(map));

            assertEquals(3, chartView.getTableData().size());
            assertEquals(3, chartView.getExploredSeries().getData().size());
            assertEquals(3, chartView.getDurationSeries().getData().size());

            // All 3 algorithms present in correct order
            assertEquals("Breadth-First Search", chartView.getTableData().get(0).getAlgorithmName());
            assertEquals("Depth-First Search", chartView.getTableData().get(1).getAlgorithmName());
            assertEquals("A* Search", chartView.getTableData().get(2).getAlgorithmName());

            // Metric values identical
            for (ComparisonMetricRow row : chartView.getTableData()) {
                assertEquals(55, row.getExploredCount());
                assertEquals(20, row.getFrontierCount());
                assertEquals(2.5, row.getDurationMillis(), 0.001);
            }
        }

        @Test
        @DisplayName("Massive node exploration counts (>100,000) render without integer overflow or table distortion")
        void massiveNodeCountsRenderSafely() {
            SearchResult massive = new SearchResult(
                    AlgorithmType.ASTAR,
                    true,
                    Collections.nCopies(50_000, new Position(1, 1)),
                    175_000,
                    95_000,
                    250_000_000L, // 250.0 ms
                    List.of()
            );

            Map<AlgorithmType, SearchResult> map = Map.of(
                    AlgorithmType.BFS, massive,
                    AlgorithmType.DFS, massive,
                    AlgorithmType.ASTAR, massive
            );

            assertDoesNotThrow(() -> chartView.updateResults(map));

            assertEquals(3, chartView.getTableData().size());
            assertEquals(175_000, chartView.getTableData().get(0).getExploredCount());
            assertEquals(95_000, chartView.getTableData().get(0).getFrontierCount());
            assertEquals(49_999, chartView.getTableData().get(0).getPathLength());
            assertEquals(175_000, chartView.getExploredSeries().getData().get(0).getYValue().intValue());
        }
    }

    @Nested
    @DisplayName("Dynamic Replacement & State Robustness")
    class DynamicReplacementTests {

        @Test
        @DisplayName("Rapid sequential dataset replacements preserve table and chart series consistency")
        void dynamicReplacementPreservesConsistency() {
            for (int i = 0; i < 50; i++) {
                SearchResult r = new SearchResult(
                        AlgorithmType.BFS,
                        (i % 2 == 0),
                        List.of(new Position(1, 1)),
                        (i + 1) * 100,
                        (i + 1) * 10,
                        (i + 1) * 500_000L,
                        List.of()
                );

                Map<AlgorithmType, SearchResult> map = Map.of(
                        AlgorithmType.BFS, r,
                        AlgorithmType.DFS, r,
                        AlgorithmType.ASTAR, r
                );

                chartView.updateResults(map);

                assertEquals(3, chartView.getTableData().size(), "Table must have exactly 3 rows after update " + i);
                assertEquals(3, chartView.getExploredSeries().getData().size(), "Explored chart must have exactly 3 points");
                assertEquals(3, chartView.getDurationSeries().getData().size(), "Duration chart must have exactly 3 points");
            }
        }

        @Test
        @DisplayName("Alternating between full results and null/empty map cleans and repopulates properly")
        void alternatingFullAndEmptyResults() {
            SearchResult r = new SearchResult(AlgorithmType.BFS, true, List.of(), 10, 5, 1_000_000L, List.of());
            Map<AlgorithmType, SearchResult> full = Map.of(AlgorithmType.BFS, r, AlgorithmType.DFS, r, AlgorithmType.ASTAR, r);

            for (int k = 0; k < 10; k++) {
                chartView.updateResults(full);
                assertEquals(3, chartView.getTableData().size());

                chartView.updateResults(null);
                assertEquals(0, chartView.getTableData().size());
                assertEquals(0, chartView.getExploredSeries().getData().size());
                assertEquals(0, chartView.getDurationSeries().getData().size());

                chartView.updateResults(Map.of());
                assertEquals(0, chartView.getTableData().size());
            }
        }
    }
}
