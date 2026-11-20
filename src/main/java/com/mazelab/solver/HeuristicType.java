package com.mazelab.solver;

import com.mazelab.model.Position;

/**
 * Enumeration of distance heuristics for targeted search algorithms (A*, Greedy Best-First).
 */
public enum HeuristicType {
    MANHATTAN("Manhattan Distance") {
        @Override
        public double calculate(Position a, Position b) {
            return Math.abs(a.row() - b.row()) + Math.abs(a.col() - b.col());
        }
    },
    EUCLIDEAN("Euclidean Distance") {
        @Override
        public double calculate(Position a, Position b) {
            int dr = a.row() - b.row();
            int dc = a.col() - b.col();
            return Math.sqrt(dr * dr + dc * dc);
        }
    },
    CHEBYSHEV("Chebyshev Distance") {
        @Override
        public double calculate(Position a, Position b) {
            return Math.max(Math.abs(a.row() - b.row()), Math.abs(a.col() - b.col()));
        }
    };

    private final String displayName;

    HeuristicType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public abstract double calculate(Position a, Position b);
}
