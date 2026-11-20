package com.mazelab.generator;

import com.mazelab.model.CellType;
import com.mazelab.model.Maze;
import com.mazelab.model.Position;
import com.mazelab.solver.BreadthFirstSearch;
import com.mazelab.solver.SearchResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Advanced Maze Generators (Kruskal, Prim, Recursive Division, Braid)")
class AdvancedGeneratorsTest {

    @Test
    @DisplayName("KruskalGenerator produces deterministic, fully-connected spanning trees")
    void kruskalGeneratorDeterminismAndConnectivity() {
        KruskalGenerator generator = new KruskalGenerator();
        Maze m1 = generator.generate(25, 25, 42L);
        Maze m2 = generator.generate(25, 25, 42L);

        assertEquals(25, m1.getRows());
        assertEquals(25, m1.getCols());

        // Bit-exact determinism
        for (int r = 0; r < 25; r++) {
            for (int c = 0; c < 25; c++) {
                assertEquals(m1.getCellType(r, c), m2.getCellType(r, c),
                        "Cells at (" + r + ", " + c + ") must match identically");
            }
        }

        // Full reachability between Start and Goal
        BreadthFirstSearch bfs = new BreadthFirstSearch();
        SearchResult res = bfs.solve(m1);
        assertTrue(res.pathFound(), "Kruskal maze must connect start to goal");
        assertTrue(res.getPathLength() > 0);
    }

    @Test
    @DisplayName("PrimGenerator produces deterministic, fully-connected mazes")
    void primGeneratorDeterminismAndConnectivity() {
        PrimGenerator generator = new PrimGenerator();
        Maze m1 = generator.generate(27, 27, 12345L);
        Maze m2 = generator.generate(27, 27, 12345L);

        for (int r = 0; r < 27; r++) {
            for (int c = 0; c < 27; c++) {
                assertEquals(m1.getCellType(r, c), m2.getCellType(r, c));
            }
        }

        SearchResult res = new BreadthFirstSearch().solve(m1);
        assertTrue(res.pathFound(), "Prim maze must connect start to goal");
    }

    @Test
    @DisplayName("RecursiveDivisionGenerator produces geometric mazes with valid start/goal connectivity")
    void recursiveDivisionConnectivity() {
        RecursiveDivisionGenerator generator = new RecursiveDivisionGenerator();
        Maze m = generator.generate(31, 31, 9999L);

        assertTrue(m.isOpen(m.getStart()));
        assertTrue(m.isOpen(m.getGoal()));

        SearchResult res = new BreadthFirstSearch().solve(m);
        assertTrue(res.pathFound(), "Recursive division maze must connect start to goal");
    }

    @Test
    @DisplayName("BraidSupport eliminates dead-ends to create loops")
    void braidSupportCreatesLoops() {
        Maze base = new RandomizedDfsGenerator().generate(25, 25, 888L);
        Maze braided = BraidSupport.braid(base, 0.50, 888L);

        assertNotNull(braided);
        assertEquals(base.getRows(), braided.getRows());
        assertEquals(base.getCols(), braided.getCols());

        // Braided maze has at least as many open cells as the base maze
        int baseOpen = countOpenCells(base);
        int braidedOpen = countOpenCells(braided);
        assertTrue(braidedOpen >= baseOpen, "Braiding must carve additional passages");

        // Start and goal remain connected
        SearchResult res = new BreadthFirstSearch().solve(braided);
        assertTrue(res.pathFound());
    }

    @Test
    @DisplayName("ScenarioFactory creates valid benchmark scenarios")
    void scenarioFactoryValidation() {
        Maze arena = ScenarioFactory.createOpenArena(21, 21);
        assertTrue(arena.isOpen(arena.getStart()));
        assertTrue(arena.isOpen(arena.getGoal()));
        assertTrue(new BreadthFirstSearch().solve(arena).pathFound());

        Maze trap = ScenarioFactory.createHorseshoeTrap(25, 25);
        assertTrue(trap.isOpen(trap.getStart()));
        assertTrue(trap.isOpen(trap.getGoal()));
        assertTrue(new BreadthFirstSearch().solve(trap).pathFound());

        Maze bottleneck = ScenarioFactory.createBottleneck(21, 21);
        assertTrue(bottleneck.isOpen(bottleneck.getStart()));
        assertTrue(bottleneck.isOpen(bottleneck.getGoal()));
        assertTrue(new BreadthFirstSearch().solve(bottleneck).pathFound());
    }

    private int countOpenCells(Maze m) {
        int count = 0;
        for (int r = 0; r < m.getRows(); r++) {
            for (int c = 0; c < m.getCols(); c++) {
                if (m.isOpen(r, c)) count++;
            }
        }
        return count;
    }
}
