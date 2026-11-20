package com.mazelab.db;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Manages the SQLite JDBC connection lifecycle, schema initialization, and table migrations.
 * Supports both on-disk database files and isolated in-memory databases with shared caching.
 */
public class DatabaseManager implements AutoCloseable {

    public static final String DEFAULT_DB_PATH = "data/mazelab.db";
    public static final String DEFAULT_JDBC_URL = "jdbc:sqlite:" + DEFAULT_DB_PATH;

    private static DatabaseManager instance;

    private final String jdbcUrl;
    private Connection keepAliveConnection;

    public DatabaseManager() {
        this(DEFAULT_JDBC_URL);
    }

    public DatabaseManager(String jdbcUrl) {
        if (jdbcUrl != null && (jdbcUrl.equals("jdbc:sqlite::memory:") || jdbcUrl.contains(":memory:"))) {
            // Use unique named in-memory database with shared cache so multiple connections share schema and data
            this.jdbcUrl = "jdbc:sqlite:file:memdb_" + System.nanoTime() + "?mode=memory&cache=shared";
            try {
                this.keepAliveConnection = DriverManager.getConnection(this.jdbcUrl);
            } catch (SQLException e) {
                throw new RuntimeException("Failed to open in-memory SQLite connection: " + e.getMessage(), e);
            }
        } else {
            this.jdbcUrl = jdbcUrl;
            ensureParentDirectory(jdbcUrl);
        }
        initSchema();
    }

    public static synchronized DatabaseManager getInstance() {
        if (instance == null) {
            instance = new DatabaseManager();
        }
        return instance;
    }

    public Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
    }

    private void ensureParentDirectory(String url) {
        if (url != null && url.startsWith("jdbc:sqlite:") && !url.contains(":memory:") && !url.contains("mode=memory")) {
            String path = url.substring("jdbc:sqlite:".length());
            File file = new File(path);
            File parent = file.getParentFile();
            if (parent != null && !parent.exists()) {
                parent.mkdirs();
            }
        }
    }

    private void initSchema() {
        String createMazesTable = """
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
        """;

        String createLogsTable = """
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
        """;

        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            stmt.execute(createMazesTable);
            stmt.execute(createLogsTable);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to initialize SQLite database schema: " + e.getMessage(), e);
        }
    }

    public String getJdbcUrl() {
        return jdbcUrl;
    }

    @Override
    public void close() {
        if (keepAliveConnection != null) {
            try {
                keepAliveConnection.close();
            } catch (SQLException ignored) {
            }
        }
    }
}
