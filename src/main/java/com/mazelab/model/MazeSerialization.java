package com.mazelab.model;

import java.util.Objects;

/**
 * Text and JSON serialization utilities for MazeLab mazes.
 * Enables exporting, importing, and sharing custom mazes.
 */
public final class MazeSerialization {

    private MazeSerialization() {}

    /**
     * Serializes a Maze to clean ASCII art representation:
     * '#' = WALL, '.' = OPEN, 'S' = START, 'G' = GOAL.
     */
    public static String toAscii(Maze maze) {
        Objects.requireNonNull(maze, "Maze cannot be null");
        int rows = maze.getRows();
        int cols = maze.getCols();
        StringBuilder sb = new StringBuilder(rows * (cols + 1));

        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                Position p = new Position(r, c);
                if (p.equals(maze.getStart())) {
                    sb.append('S');
                } else if (p.equals(maze.getGoal())) {
                    sb.append('G');
                } else if (maze.isWall(r, c)) {
                    sb.append('#');
                } else {
                    sb.append('.');
                }
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    /**
     * Parses an ASCII art representation into an immutable Maze.
     * Expects rows of identical length with odd dimensions >= 3.
     */
    public static Maze fromAscii(String ascii) {
        Objects.requireNonNull(ascii, "ASCII content cannot be null");
        String[] lines = ascii.lines().map(String::stripTrailing).filter(l -> !l.isEmpty()).toArray(String[]::new);
        if (lines.length < 3) {
            throw new IllegalArgumentException("ASCII maze must have at least 3 rows");
        }

        int rows = lines.length;
        int cols = lines[0].length();

        for (int r = 1; r < rows; r++) {
            if (lines[r].length() != cols) {
                throw new IllegalArgumentException("Inconsistent row lengths in ASCII maze: expected " + cols + ", got " + lines[r].length() + " at line " + r);
            }
        }

        CellType[][] grid = new CellType[rows][cols];
        Position start = null;
        Position goal = null;

        for (int r = 0; r < rows; r++) {
            String line = lines[r];
            for (int c = 0; c < cols; c++) {
                char ch = line.charAt(c);
                switch (ch) {
                    case '#' -> grid[r][c] = CellType.WALL;
                    case '.' -> grid[r][c] = CellType.OPEN;
                    case 'S', 's' -> {
                        grid[r][c] = CellType.OPEN;
                        start = new Position(r, c);
                    }
                    case 'G', 'g' -> {
                        grid[r][c] = CellType.OPEN;
                        goal = new Position(r, c);
                    }
                    default -> throw new IllegalArgumentException("Unknown ASCII character '" + ch + "' at (" + r + ", " + c + ")");
                }
            }
        }

        if (start == null) {
            start = new Position(1, 1);
            grid[1][1] = CellType.OPEN;
        }
        if (goal == null) {
            goal = new Position(rows - 2, cols - 2);
            grid[rows - 2][cols - 2] = CellType.OPEN;
        }

        return new Maze(rows, cols, grid, start, goal);
    }
}
