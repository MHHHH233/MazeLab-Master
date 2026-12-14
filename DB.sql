-- MazeLab SQLite schema
-- Matches DatabaseManager.initSchema() and data/mazelab.db.
-- To see existing rows, open data/mazelab.db in a SQLite viewer
-- and run the SELECT statements in the inspection section below.

-- A saved maze stores its layout, endpoints, and generation details.
CREATE TABLE IF NOT EXISTS saved_mazes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    name TEXT NOT NULL,
    rows INTEGER NOT NULL,
    cols INTEGER NOT NULL,
    seed INTEGER NOT NULL,
    generator TEXT NOT NULL,
    start_row INTEGER NOT NULL,
    start_col INTEGER NOT NULL,
    goal_row INTEGER NOT NULL,
    goal_col INTEGER NOT NULL,
    ascii_layout TEXT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- One row describes one algorithm run and its measured result.
CREATE TABLE IF NOT EXISTS execution_logs (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    algorithm TEXT NOT NULL,
    maze_rows INTEGER NOT NULL,
    maze_cols INTEGER NOT NULL,
    maze_seed INTEGER NOT NULL,
    path_found BOOLEAN NOT NULL,
    explored_count INTEGER NOT NULL,
    frontier_count INTEGER NOT NULL,
    path_length INTEGER NOT NULL,
    duration_nanos INTEGER NOT NULL,
    duration_ms REAL NOT NULL,
    executed_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Inspection queries

-- List saved mazes with the newest first.
SELECT id, name, rows, cols, seed, generator, created_at
FROM saved_mazes
ORDER BY id DESC;

-- Show the full text layout of the newest maze.
-- The symbols are # for wall, . for open cell, S for start, and G for goal.
SELECT id, name, ascii_layout
FROM saved_mazes
ORDER BY id DESC
LIMIT 1;

-- Show the latest ten searches.
SELECT id, algorithm, maze_rows, maze_cols, path_found,
       explored_count, frontier_count, path_length, duration_ms, executed_at
FROM execution_logs
ORDER BY id DESC
LIMIT 10;
