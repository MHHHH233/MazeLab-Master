package com.mazelab.db;

import com.mazelab.generator.RandomizedDfsGenerator;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.AStarSearch;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.SearchResult;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SQLite JDBC Database Persistence & DAO Tests")
class DatabasePersistenceTest {

    private DatabaseManager dbManager;
    private MazeDao mazeDao;
    private ExecutionLogDao logDao;
    private Maze sampleMaze;

    @BeforeEach
    void setUp() {
        // Use isolated in-memory SQLite database for test execution
        dbManager = new DatabaseManager("jdbc:sqlite::memory:");
        mazeDao = new MazeDao(dbManager);
        logDao = new ExecutionLogDao(dbManager);

        RandomizedDfsGenerator generator = new RandomizedDfsGenerator();
        sampleMaze = generator.generate(15, 15, 42L);
    }

    @AfterEach
    void tearDown() {
        if (dbManager != null) {
            dbManager.close();
        }
    }

    @Test
    @DisplayName("DatabaseManager initializes schema and creates tables")
    void schemaInitializationSucceeds() {
        assertNotNull(dbManager.getJdbcUrl());
        assertTrue(dbManager.getJdbcUrl().contains("mode=memory"));
    }

    @Test
    @DisplayName("MazeDao persists maze and returns generated ID")
    void saveMazeReturnsGeneratedId() {
        long id = mazeDao.saveMaze("Test Lab Alpha", sampleMaze, 42L, "RandomizedDFS");
        assertTrue(id > 0, "Generated ID should be positive");

        Optional<Maze> retrievedOpt = mazeDao.getMazeById(id);
        assertTrue(retrievedOpt.isPresent());

        Maze retrieved = retrievedOpt.get();
        assertEquals(sampleMaze.getRows(), retrieved.getRows());
        assertEquals(sampleMaze.getCols(), retrieved.getCols());
        assertEquals(sampleMaze.getStart(), retrieved.getStart());
        assertEquals(sampleMaze.getGoal(), retrieved.getGoal());
        assertEquals(sampleMaze.isWall(1, 1), retrieved.isWall(1, 1));
    }

    @Test
    @DisplayName("MazeDao getRecordById returns complete SavedMazeRecord metadata")
    void getRecordByIdReturnsMetadata() {
        long id = mazeDao.saveMaze("Metadata Maze", sampleMaze, 100L, "Kruskal");
        Optional<SavedMazeRecord> recOpt = mazeDao.getRecordById(id);

        assertTrue(recOpt.isPresent());
        SavedMazeRecord rec = recOpt.get();
        assertEquals(id, rec.id());
        assertEquals("Metadata Maze", rec.name());
        assertEquals(15, rec.rows());
        assertEquals(15, rec.cols());
        assertEquals(100L, rec.seed());
        assertEquals("Kruskal", rec.generator());
        assertNotNull(rec.createdAt());
        assertNotNull(rec.asciiLayout());
    }

    @Test
    @DisplayName("MazeDao getAllSavedMazes returns all saved mazes ordered descending")
    void getAllSavedMazesReturnsDescendingOrder() {
        mazeDao.saveMaze("Maze 1", sampleMaze, 1L, "DFS");
        mazeDao.saveMaze("Maze 2", sampleMaze, 2L, "Prim");
        mazeDao.saveMaze("Maze 3", sampleMaze, 3L, "Kruskal");

        List<SavedMazeRecord> all = mazeDao.getAllSavedMazes();
        assertEquals(3, all.size());
        assertEquals("Maze 3", all.get(0).name());
        assertEquals("Maze 2", all.get(1).name());
        assertEquals("Maze 1", all.get(2).name());
    }

    @Test
    @DisplayName("MazeDao deleteMaze removes specific maze")
    void deleteMazeRemovesTarget() {
        long id1 = mazeDao.saveMaze("To Keep", sampleMaze, 1L, "DFS");
        long id2 = mazeDao.saveMaze("To Delete", sampleMaze, 2L, "DFS");

        boolean deleted = mazeDao.deleteMaze(id2);
        assertTrue(deleted);

        assertFalse(mazeDao.getMazeById(id2).isPresent());
        assertTrue(mazeDao.getMazeById(id1).isPresent());
    }

    @Test
    @DisplayName("MazeDao deleteAll clears entire table")
    void deleteAllClearsMazes() {
        mazeDao.saveMaze("M1", sampleMaze, 1L, "DFS");
        mazeDao.saveMaze("M2", sampleMaze, 2L, "DFS");
        assertEquals(2, mazeDao.getAllSavedMazes().size());

        mazeDao.deleteAll();
        assertTrue(mazeDao.getAllSavedMazes().isEmpty());
    }

    @Test
    @DisplayName("ExecutionLogDao records and queries search telemetry")
    void logExecutionAndQueryRecent() {
        BreadthFirstSearch bfs = new BreadthFirstSearch();
        SearchResult bfsResult = bfs.solve(sampleMaze);

        long logId = logDao.logExecution(bfsResult, sampleMaze, 42L);
        assertTrue(logId > 0);

        List<ExecutionLogRecord> logs = logDao.getRecentLogs(10);
        assertFalse(logs.isEmpty());
        ExecutionLogRecord log = logs.get(0);

        assertEquals(logId, log.id());
        assertEquals(com.mazelab.solver.AlgorithmType.BFS.getDisplayName(), log.algorithm());
        assertEquals(sampleMaze.getRows(), log.rows());
        assertEquals(sampleMaze.getCols(), log.cols());
        assertEquals(bfsResult.pathFound(), log.pathFound());
        assertEquals(bfsResult.exploredCount(), log.exploredCount());
        assertEquals(bfsResult.frontierCount(), log.frontierCount());
        assertEquals(bfsResult.getPathLength(), log.pathLength());
        assertNotNull(log.executedAt());
    }

    @Test
    @DisplayName("ExecutionLogDao computes aggregated statistics across algorithms")
    void aggregatedStatsCalculation() {
        BreadthFirstSearch bfs = new BreadthFirstSearch();
        SearchResult bfsResult = bfs.solve(sampleMaze);

        AStarSearch astar = new AStarSearch();
        SearchResult astarResult = astar.solve(sampleMaze);

        logDao.logExecution(bfsResult, sampleMaze, 42L);
        logDao.logExecution(bfsResult, sampleMaze, 42L);
        logDao.logExecution(astarResult, sampleMaze, 42L);

        List<AlgorithmStats> statsList = logDao.getAggregatedStats();
        assertEquals(2, statsList.size(), "Should have stats for 2 distinct algorithms");

        AlgorithmStats astarStats = statsList.stream()
                .filter(s -> s.algorithm().contains("A*"))
                .findFirst().orElseThrow();
        assertEquals(1, astarStats.totalRuns());
        assertEquals(1, astarStats.successfulRuns());
        assertTrue(astarStats.avgExplored() > 0);

        AlgorithmStats bfsStats = statsList.stream()
                .filter(s -> s.algorithm().contains("Breadth"))
                .findFirst().orElseThrow();
        assertEquals(2, bfsStats.totalRuns());
        assertEquals(2, bfsStats.successfulRuns());
    }

    @Test
    @DisplayName("ExecutionLogDao clearLogs empties execution telemetry history")
    void clearLogsEmptiesHistory() {
        BreadthFirstSearch bfs = new BreadthFirstSearch();
        logDao.logExecution(bfs.solve(sampleMaze), sampleMaze, 42L);
        assertFalse(logDao.getRecentLogs(10).isEmpty());

        logDao.clearLogs();
        assertTrue(logDao.getRecentLogs(10).isEmpty());
        assertTrue(logDao.getAggregatedStats().isEmpty());
    }
}
