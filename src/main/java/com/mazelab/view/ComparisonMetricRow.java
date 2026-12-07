package com.mazelab.view;

import com.mazelab.solver.AlgorithmType;
import com.mazelab.solver.SearchResult;

/**
 * Immutable row representation for algorithm benchmark comparison tabular summary.
 */
public class ComparisonMetricRow {

    private final AlgorithmType algorithmType;
    private final String algorithmName;
    private final String status;
    private final int pathLength;
    private final Integer movesVsBfs;
    private final int exploredCount;
    private final int frontierCount;
    private final double durationMillis;

    public ComparisonMetricRow(AlgorithmType algorithmType, SearchResult result) {
        this(algorithmType, result, null);
    }

    public ComparisonMetricRow(AlgorithmType algorithmType, SearchResult result, SearchResult bfsBaseline) {
        this.algorithmType = algorithmType;
        this.algorithmName = algorithmType.getDisplayName();
        this.movesVsBfs = result != null && result.pathFound() && bfsBaseline != null && bfsBaseline.pathFound()
                ? result.getPathLength() - bfsBaseline.getPathLength()
                : null;
        if (result != null) {
            this.status = result.pathFound() ? "SOLVED" : "NO PATH";
            this.pathLength = result.getPathLength();
            this.exploredCount = result.exploredCount();
            this.frontierCount = result.frontierCount();
            this.durationMillis = result.getDurationMillis();
        } else {
            this.status = "NOT RUN";
            this.pathLength = 0;
            this.exploredCount = 0;
            this.frontierCount = 0;
            this.durationMillis = 0.0;
        }
    }

    public ComparisonMetricRow(String algorithmName, String status, int pathLength,
                               int exploredCount, int frontierCount, double durationMillis) {
        this.algorithmType = null;
        this.algorithmName = algorithmName;
        this.status = status;
        this.pathLength = pathLength;
        this.movesVsBfs = null;
        this.exploredCount = exploredCount;
        this.frontierCount = frontierCount;
        this.durationMillis = durationMillis;
    }

    public AlgorithmType getAlgorithmType() {
        return algorithmType;
    }

    public String getAlgorithmName() {
        return algorithmName;
    }

    public String getStatus() {
        return status;
    }

    public int getPathLength() {
        return pathLength;
    }

    public Integer getMovesVsBfs() {
        return movesVsBfs;
    }

    public int getExploredCount() {
        return exploredCount;
    }

    public int getFrontierCount() {
        return frontierCount;
    }

    public double getDurationMillis() {
        return durationMillis;
    }

    public String getFormattedDuration() {
        return String.format("%.3f ms", durationMillis);
    }
}
