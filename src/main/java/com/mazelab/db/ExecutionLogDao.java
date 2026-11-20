package com.mazelab.db;

import com.mazelab.model.Maze;
import com.mazelab.solver.SearchResult;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Data Access Object for persisting and aggregating algorithmic search logs via JDBC.
 */
public class ExecutionLogDao {

    private final DatabaseManager dbManager;

    public ExecutionLogDao() {
        this(DatabaseManager.getInstance());
    }

    public ExecutionLogDao(DatabaseManager dbManager) {
        this.dbManager = Objects.requireNonNull(dbManager, "DatabaseManager cannot be null");
    }

    public long logExecution(SearchResult result, Maze maze, long seed) {
        Objects.requireNonNull(result, "SearchResult cannot be null");
        Objects.requireNonNull(maze, "Maze cannot be null");

        String sql = """
            INSERT INTO execution_logs (algorithm, maze_rows, maze_cols, maze_seed, path_found, explored_count, frontier_count, path_length, duration_nanos, duration_ms)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
        """;

        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, result.algorithm().getDisplayName());
            ps.setInt(2, maze.getRows());
            ps.setInt(3, maze.getCols());
            ps.setLong(4, seed);
            ps.setBoolean(5, result.pathFound());
            ps.setInt(6, result.exploredCount());
            ps.setInt(7, result.frontierCount());
            ps.setInt(8, result.getPathLength());
            ps.setLong(9, result.durationNanos());
            ps.setDouble(10, result.getDurationMillis());

            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
            return -1L;
        } catch (SQLException e) {
            throw new RuntimeException("Error logging execution via JDBC: " + e.getMessage(), e);
        }
    }

    public List<ExecutionLogRecord> getRecentLogs(int limit) {
        String sql = "SELECT id, algorithm, maze_rows, maze_cols, maze_seed, path_found, explored_count, frontier_count, path_length, duration_nanos, duration_ms, executed_at FROM execution_logs ORDER BY id DESC LIMIT ?;";
        List<ExecutionLogRecord> list = new ArrayList<>();

        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, Math.max(1, limit));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new ExecutionLogRecord(
                            rs.getLong("id"),
                            rs.getString("algorithm"),
                            rs.getInt("maze_rows"),
                            rs.getInt("maze_cols"),
                            rs.getLong("maze_seed"),
                            rs.getBoolean("path_found"),
                            rs.getInt("explored_count"),
                            rs.getInt("frontier_count"),
                            rs.getInt("path_length"),
                            rs.getLong("duration_nanos"),
                            rs.getDouble("duration_ms"),
                            rs.getString("executed_at")
                    ));
                }
            }
            return list;
        } catch (SQLException e) {
            throw new RuntimeException("Error querying execution logs via JDBC: " + e.getMessage(), e);
        }
    }

    public List<AlgorithmStats> getAggregatedStats() {
        String sql = """
            SELECT algorithm,
                   COUNT(*) as total_runs,
                   SUM(CASE WHEN path_found = 1 THEN 1 ELSE 0 END) as successful_runs,
                   AVG(explored_count) as avg_explored,
                   AVG(duration_ms) as avg_duration,
                   MIN(path_length) as min_path
            FROM execution_logs
            GROUP BY algorithm
            ORDER BY algorithm ASC;
        """;

        List<AlgorithmStats> stats = new ArrayList<>();

        try (Connection conn = dbManager.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                stats.add(new AlgorithmStats(
                        rs.getString("algorithm"),
                        rs.getInt("total_runs"),
                        rs.getInt("successful_runs"),
                        rs.getDouble("avg_explored"),
                        rs.getDouble("avg_duration"),
                        rs.getInt("min_path")
                ));
            }
            return stats;
        } catch (SQLException e) {
            throw new RuntimeException("Error computing algorithm stats via JDBC: " + e.getMessage(), e);
        }
    }

    public void clearLogs() {
        String sql = "DELETE FROM execution_logs;";
        try (Connection conn = dbManager.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Error clearing execution logs: " + e.getMessage(), e);
        }
    }
}
