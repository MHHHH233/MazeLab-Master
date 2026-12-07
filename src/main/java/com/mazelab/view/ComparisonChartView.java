package com.mazelab.view;

import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.SearchResult;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TitledPane;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Map;

/**
 * Composite view component hosting the comparative metrics table and dual BarCharts
 * (Explored Cells and Execution Duration) styled with DESIGN.md Axelar theme.
 */
public class ComparisonChartView extends VBox {

    public static final String COLOR_BFS = "#5b76ff";            // Node Violet
    public static final String COLOR_DFS = "#ff2ad4";            // Node Magenta
    public static final String COLOR_ASTAR = "#16c4ff";          // Node Cyan
    public static final String COLOR_DIJKSTRA = "#00e5a3";       // Mint Green
    public static final String COLOR_GREEDY = "#ffb020";         // Amber Gold
    public static final String COLOR_BIDIRECTIONAL = "#b366ff";  // Electric Violet

    private final TableView<ComparisonMetricRow> table;
    private final ObservableList<ComparisonMetricRow> tableData = FXCollections.observableArrayList();

    private final BarChart<String, Number> exploredChart;
    private final BarChart<String, Number> durationChart;

    private final XYChart.Series<String, Number> exploredSeries;
    private final XYChart.Series<String, Number> durationSeries;

    /**
     * Constructs the ComparisonChartView with default styled table and charts.
     */
    public ComparisonChartView() {
        super(16);
        getStyleClass().add("comparison-dashboard");
        setPadding(new Insets(16));

        table = createMetricsTable();
        table.setItems(tableData);
        VBox tableCard = wrapInCard("Path length and search effort", table);
        tableCard.setPrefHeight(250);
        tableCard.setMinHeight(250);

        exploredChart = createExploredChart();
        durationChart = createDurationChart();

        exploredSeries = new XYChart.Series<>();
        exploredSeries.setName("Explored cells");
        exploredChart.getData().add(exploredSeries);
        VBox exploredCard = wrapInCard("Cells explored", exploredChart);
        VBox.setVgrow(exploredCard, Priority.ALWAYS);

        durationSeries = new XYChart.Series<>();
        durationSeries.setName("Duration (ms)");
        durationChart.getData().add(durationSeries);
        durationChart.setMinHeight(100);
        durationChart.setPrefHeight(125);
        TitledPane timing = new TitledPane("Single-run timing", durationChart);
        timing.getStyleClass().add("comparison-timing");
        timing.setExpanded(false);
        timing.setAnimated(false);

        getChildren().addAll(tableCard, exploredCard, timing);
    }

    /**
     * Displays results for the available algorithms, with BFS as the shortest-path baseline.
     *
     * @param results map of algorithm types to their SearchResults
     */
    public void updateResults(Map<AlgorithmType, SearchResult> results) {
        tableData.clear();
        exploredSeries.getData().clear();
        durationSeries.getData().clear();

        if (results == null || results.isEmpty()) {
            return;
        }

        List<AlgorithmType> orderedTypes = List.of(
                AlgorithmType.BFS,
                AlgorithmType.DFS,
                AlgorithmType.ASTAR,
                AlgorithmType.DIJKSTRA,
                AlgorithmType.GREEDY_BEST_FIRST,
                AlgorithmType.BIDIRECTIONAL_BFS
        );

        SearchResult bfsBaseline = results.get(AlgorithmType.BFS);
        for (AlgorithmType type : orderedTypes) {
            SearchResult result = results.get(type);
            if (result != null) {
                tableData.add(new ComparisonMetricRow(type, result, bfsBaseline));
                String label = switch (type) {
                    case BFS -> "BFS";
                    case DFS -> "DFS";
                    case ASTAR -> "A*";
                    case DIJKSTRA -> "Dijkstra";
                    case GREEDY_BEST_FIRST -> "Greedy";
                    case BIDIRECTIONAL_BFS -> "Bi-BFS";
                };

                XYChart.Data<String, Number> exploredPoint = new XYChart.Data<>(label, result.exploredCount());
                exploredSeries.getData().add(exploredPoint);
                applyBarColor(exploredPoint, getAlgorithmColor(type));

                XYChart.Data<String, Number> durationPoint = new XYChart.Data<>(label, result.getDurationMillis());
                durationSeries.getData().add(durationPoint);
                applyBarColor(durationPoint, getAlgorithmColor(type));
            }
        }
    }

    private void applyBarColor(XYChart.Data<String, Number> dataPoint, String colorHex) {
        if (dataPoint.getNode() != null) {
            dataPoint.getNode().setStyle("-fx-bar-fill: " + colorHex + ";");
        } else {
            dataPoint.nodeProperty().addListener((obs, oldNode, newNode) -> {
                if (newNode != null) {
                    newNode.setStyle("-fx-bar-fill: " + colorHex + ";");
                }
            });
        }
    }

    public static String getAlgorithmColor(AlgorithmType type) {
        return switch (type) {
            case BFS -> COLOR_BFS;
            case DFS -> COLOR_DFS;
            case ASTAR -> COLOR_ASTAR;
            case DIJKSTRA -> COLOR_DIJKSTRA;
            case GREEDY_BEST_FIRST -> COLOR_GREEDY;
            case BIDIRECTIONAL_BFS -> COLOR_BIDIRECTIONAL;
        };
    }

    public static BarChart<String, Number> createExploredChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Algorithm");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Explored Cells");
        yAxis.setForceZeroInRange(true);

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.getStyleClass().add("mazelab-chart");
        return chart;
    }

    public static BarChart<String, Number> createDurationChart() {
        CategoryAxis xAxis = new CategoryAxis();
        xAxis.setLabel("Algorithm");
        NumberAxis yAxis = new NumberAxis();
        yAxis.setLabel("Duration (ms)");
        yAxis.setForceZeroInRange(true);

        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setAnimated(false);
        chart.setLegendVisible(false);
        chart.getStyleClass().add("mazelab-chart");
        return chart;
    }

    public static TableView<ComparisonMetricRow> createMetricsTable() {
        TableView<ComparisonMetricRow> table = new TableView<>();
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setFixedCellSize(26);
        table.getStyleClass().add("comparison-table");
        table.setPlaceholder(new Label("Select Compare all 6 in the maze view to compare the current maze."));

        TableColumn<ComparisonMetricRow, String> algoCol = new TableColumn<>("ALGORITHM");
        algoCol.setCellValueFactory(new PropertyValueFactory<>("algorithmName"));
        algoCol.setMinWidth(145);
        algoCol.setPrefWidth(158);

        TableColumn<ComparisonMetricRow, String> statusCol = new TableColumn<>("STATUS");
        statusCol.setCellValueFactory(new PropertyValueFactory<>("status"));
        statusCol.setMinWidth(64);

        TableColumn<ComparisonMetricRow, Integer> pathCol = new TableColumn<>("PATH LENGTH");
        pathCol.setCellValueFactory(data -> {
            ComparisonMetricRow row = data.getValue();
            return new ReadOnlyObjectWrapper<>("SOLVED".equals(row.getStatus()) ? row.getPathLength() : null);
        });
        pathCol.setCellFactory(col -> moveCountCell(false));
        pathCol.setMinWidth(88);

        TableColumn<ComparisonMetricRow, Integer> deltaCol = new TableColumn<>("VS BFS");
        deltaCol.setCellValueFactory(new PropertyValueFactory<>("movesVsBfs"));
        deltaCol.setCellFactory(col -> moveCountCell(true));
        deltaCol.setMinWidth(55);

        TableColumn<ComparisonMetricRow, Integer> exploredCol = new TableColumn<>("EXPLORED");
        exploredCol.setCellValueFactory(new PropertyValueFactory<>("exploredCount"));
        exploredCol.setMinWidth(70);

        TableColumn<ComparisonMetricRow, Integer> frontierCol = new TableColumn<>("QUEUED");
        frontierCol.setCellValueFactory(new PropertyValueFactory<>("frontierCount"));
        frontierCol.setMinWidth(58);

        TableColumn<ComparisonMetricRow, String> durCol = new TableColumn<>("TIME");
        durCol.setCellValueFactory(new PropertyValueFactory<>("formattedDuration"));
        durCol.setMinWidth(73);

        // Highlight status cells
        statusCol.setCellFactory(col -> new TableCell<>() {
            @Override
            protected void updateItem(String item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(item);
                    if ("SOLVED".equalsIgnoreCase(item)) {
                        setStyle("-fx-text-fill: #33ffac; -fx-font-weight: bold;"); // Node Green
                    } else {
                        setStyle("-fx-text-fill: #ff4d6d; -fx-font-weight: bold;");
                    }
                }
            }
        });

        table.getColumns().add(algoCol);
        table.getColumns().add(pathCol);
        table.getColumns().add(deltaCol);
        table.getColumns().add(exploredCol);
        table.getColumns().add(statusCol);
        table.getColumns().add(frontierCol);
        table.getColumns().add(durCol);

        return table;
    }

    private static TableCell<ComparisonMetricRow, Integer> moveCountCell(boolean showPlus) {
        return new TableCell<>() {
            @Override
            protected void updateItem(Integer item, boolean empty) {
                super.updateItem(item, empty);
                if (empty) {
                    setText(null);
                } else if (item == null) {
                    setText("\u2014");
                } else {
                    setText(showPlus && item > 0 ? "+" + item : item.toString());
                }
            }
        };
    }

    private static VBox wrapInCard(String title, javafx.scene.Node content) {
        VBox card = new VBox(8);
        card.getStyleClass().add("card");
        HBox header = new HBox(8);
        header.setAlignment(Pos.CENTER_LEFT);
        javafx.scene.layout.Pane dot = new javafx.scene.layout.Pane();
        dot.getStyleClass().addAll("node-dot", "dot-orange");
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("card-title");
        header.getChildren().addAll(dot, titleLabel);

        card.getChildren().addAll(header, content);
        VBox.setVgrow(content, Priority.ALWAYS);
        return card;
    }

    // --- Accessors ---

    public TableView<ComparisonMetricRow> getTable() {
        return table;
    }

    public ObservableList<ComparisonMetricRow> getTableData() {
        return tableData;
    }

    public BarChart<String, Number> getExploredChart() {
        return exploredChart;
    }

    public BarChart<String, Number> getDurationChart() {
        return durationChart;
    }

    public XYChart.Series<String, Number> getExploredSeries() {
        return exploredSeries;
    }

    public XYChart.Series<String, Number> getDurationSeries() {
        return durationSeries;
    }
}
