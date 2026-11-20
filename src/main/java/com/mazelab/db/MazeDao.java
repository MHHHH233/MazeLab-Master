package com.mazelab.db;

import com.mazelab.model.Maze;
import com.mazelab.model.MazeSerialization;
import com.mazelab.model.Position;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Data Access Object for persisting and querying Maze records via JDBC.
 */
public class MazeDao {

    private final DatabaseManager dbManager;

    public MazeDao() {
        this(DatabaseManager.getInstance());
    }

    public MazeDao(DatabaseManager dbManager) {
        this.dbManager = Objects.requireNonNull(dbManager, "DatabaseManager cannot be null");
    }

    public long saveMaze(String name, Maze maze, long seed, String generator) {
        Objects.requireNonNull(name, "Maze name cannot be null");
        Objects.requireNonNull(maze, "Maze cannot be null");

        String sql = """
            INSERT INTO saved_mazes (name, rows, cols, seed, generator, start_row, start_col, goal_row, goal_col, ascii_layout)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
        """;

        String ascii = MazeSerialization.toAscii(maze);

        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, name.trim().isEmpty() ? "Untitled Maze" : name.trim());
            ps.setInt(2, maze.getRows());
            ps.setInt(3, maze.getCols());
            ps.setLong(4, seed);
            ps.setString(5, generator != null ? generator : "Unknown");
            ps.setInt(6, maze.getStart().row());
            ps.setInt(7, maze.getStart().col());
            ps.setInt(8, maze.getGoal().row());
            ps.setInt(9, maze.getGoal().col());
            ps.setString(10, ascii);

            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
            return -1L;
        } catch (SQLException e) {
            throw new RuntimeException("Error saving maze via JDBC: " + e.getMessage(), e);
        }
    }

    public List<SavedMazeRecord> getAllSavedMazes() {
        String sql = "SELECT id, name, rows, cols, seed, generator, start_row, start_col, goal_row, goal_col, ascii_layout, created_at FROM saved_mazes ORDER BY id DESC;";
        List<SavedMazeRecord> list = new ArrayList<>();

        try (Connection conn = dbManager.getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {

            while (rs.next()) {
                list.add(mapRecord(rs));
            }
            return list;
        } catch (SQLException e) {
            throw new RuntimeException("Error querying saved mazes via JDBC: " + e.getMessage(), e);
        }
    }

    public Optional<Maze> getMazeById(long id) {
        String sql = "SELECT ascii_layout FROM saved_mazes WHERE id = ?;";

        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String ascii = rs.getString("ascii_layout");
                    return Optional.of(MazeSerialization.fromAscii(ascii));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new RuntimeException("Error loading maze by id via JDBC: " + e.getMessage(), e);
        }
    }

    public Optional<SavedMazeRecord> getRecordById(long id) {
        String sql = "SELECT id, name, rows, cols, seed, generator, start_row, start_col, goal_row, goal_col, ascii_layout, created_at FROM saved_mazes WHERE id = ?;";

        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRecord(rs));
                }
            }
            return Optional.empty();
        } catch (SQLException e) {
            throw new RuntimeException("Error querying maze record by id via JDBC: " + e.getMessage(), e);
        }
    }

    public boolean deleteMaze(long id) {
        String sql = "DELETE FROM saved_mazes WHERE id = ?;";

        try (Connection conn = dbManager.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new RuntimeException("Error deleting maze by id via JDBC: " + e.getMessage(), e);
        }
    }

    public void deleteAll() {
        String sql = "DELETE FROM saved_mazes;";
        try (Connection conn = dbManager.getConnection(); Statement stmt = conn.createStatement()) {
            stmt.executeUpdate(sql);
        } catch (SQLException e) {
            throw new RuntimeException("Error clearing saved mazes: " + e.getMessage(), e);
        }
    }

    private SavedMazeRecord mapRecord(ResultSet rs) throws SQLException {
        return new SavedMazeRecord(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getInt("rows"),
                rs.getInt("cols"),
                rs.getLong("seed"),
                rs.getString("generator"),
                new Position(rs.getInt("start_row"), rs.getInt("start_col")),
                new Position(rs.getInt("goal_row"), rs.getInt("goal_col")),
                rs.getString("ascii_layout"),
                rs.getString("created_at")
        );
    }
}
