package com.mazelab.model;

import java.util.Objects;

/**
 * An immutable 2D grid position represented by row and column coordinates.
 *
 * @param row the 0-based row index (vertical axis, increasing downwards)
 * @param col the 0-based column index (horizontal axis, increasing rightwards)
 */
public record Position(int row, int col) {

    /**
     * Returns a new Position translated by the specified row and column offsets.
     *
     * @param dRow the row offset
     * @param dCol the column offset
     * @return the new translated Position
     */
    public Position translate(int dRow, int dCol) {
        return new Position(this.row + dRow, this.col + dCol);
    }

    /**
     * Computes the Manhattan distance (|r1 - r2| + |c1 - c2|) between this position and target.
     *
     * @param target the destination position, non-null
     * @return the Manhattan distance
     */
    public int manhattanDistanceTo(Position target) {
        Objects.requireNonNull(target, "Target position cannot be null");
        return Math.abs(this.row - target.row()) + Math.abs(this.col - target.col());
    }
}
