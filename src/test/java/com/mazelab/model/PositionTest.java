package com.mazelab.model;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Feature F1: Position Model & Coordinate Unit Tests")
class PositionTest {

    @Test
    @Tag("tier1")
    @DisplayName("F1-T1-01: Position translation across all 4 quadrants and identity")
    void testPositionTranslationAllQuadrants() {
        Position p = new Position(10, 20);

        // Identity translation
        assertEquals(new Position(10, 20), p.translate(0, 0));

        // Quadrant 1 (+, +)
        assertEquals(new Position(15, 27), p.translate(5, 7));

        // Quadrant 2 (-, +)
        assertEquals(new Position(7, 24), p.translate(-3, 4));

        // Quadrant 3 (-, -)
        assertEquals(new Position(7, 16), p.translate(-3, -4));

        // Quadrant 4 (+, -)
        assertEquals(new Position(18, 12), p.translate(8, -8));
    }

    @Test
    @Tag("tier1")
    @DisplayName("F1-T1-02: Manhattan distance satisfies metric axioms (non-negativity, identity, symmetry, triangle inequality)")
    void testManhattanDistanceMetricAxioms() {
        Position a = new Position(2, 3);
        Position b = new Position(8, 11);
        Position c = new Position(5, 20);

        // Axiom 1: Non-negativity d(x, y) >= 0
        assertTrue(a.manhattanDistanceTo(b) >= 0);
        assertTrue(b.manhattanDistanceTo(c) >= 0);
        assertTrue(a.manhattanDistanceTo(c) >= 0);

        // Axiom 2: Identity of indiscernibles d(x, y) == 0 iff x == y
        assertEquals(0, a.manhattanDistanceTo(a));
        assertEquals(0, b.manhattanDistanceTo(b));
        assertEquals(0, c.manhattanDistanceTo(c));

        // Axiom 3: Symmetry d(x, y) == d(y, x)
        int distAB = a.manhattanDistanceTo(b);
        int distBA = b.manhattanDistanceTo(a);
        assertEquals(14, distAB); // |2-8| + |3-11| = 6 + 8 = 14
        assertEquals(distAB, distBA);

        int distBC = b.manhattanDistanceTo(c);
        int distCB = c.manhattanDistanceTo(b);
        assertEquals(12, distBC); // |8-5| + |11-20| = 3 + 9 = 12
        assertEquals(distBC, distCB);

        int distAC = a.manhattanDistanceTo(c);
        int distCA = c.manhattanDistanceTo(a);
        assertEquals(20, distAC); // |2-5| + |3-20| = 3 + 17 = 20
        assertEquals(distAC, distCA);

        // Axiom 4: Triangle inequality d(x, z) <= d(x, y) + d(y, z)
        // 20 <= 14 + 12 = 26
        assertTrue(distAC <= distAB + distBC, "Triangle inequality must hold: " + distAC + " <= " + distAB + " + " + distBC);
    }

    @Test
    @Tag("tier1")
    @DisplayName("F1-T1-03: Position record value equality, symmetry, and hash code contract")
    void testPositionEqualityAndHashCode() {
        Position p1 = new Position(4, 7);
        Position p2 = new Position(4, 7);
        Position p3 = new Position(7, 4);

        // Reflexive
        assertEquals(p1, p1);

        // Symmetric
        assertEquals(p1, p2);
        assertEquals(p2, p1);

        // Hash code consistency
        assertEquals(p1.hashCode(), p2.hashCode());

        // Inequality with differing coordinates
        assertNotEquals(p1, p3);
        assertNotEquals(p2, p3);

        // Non-nullity
        assertNotEquals(p1, null);

        // Type safety
        assertNotEquals(p1, "4,7");
    }

    @Test
    @Tag("tier1")
    @DisplayName("F1-T1-04: Direction offsets and opposite mappings")
    void testDirectionEnumPropertiesAndOpposites() {
        // UP: -1 row, 0 col
        assertEquals(-1, Direction.UP.getDeltaRow());
        assertEquals(0, Direction.UP.getDeltaCol());
        assertEquals(Direction.DOWN, Direction.UP.opposite());

        // DOWN: +1 row, 0 col
        assertEquals(1, Direction.DOWN.getDeltaRow());
        assertEquals(0, Direction.DOWN.getDeltaCol());
        assertEquals(Direction.UP, Direction.DOWN.opposite());

        // LEFT: 0 row, -1 col
        assertEquals(0, Direction.LEFT.getDeltaRow());
        assertEquals(-1, Direction.LEFT.getDeltaCol());
        assertEquals(Direction.RIGHT, Direction.LEFT.opposite());

        // RIGHT: 0 row, +1 col
        assertEquals(0, Direction.RIGHT.getDeltaRow());
        assertEquals(1, Direction.RIGHT.getDeltaCol());
        assertEquals(Direction.LEFT, Direction.RIGHT.opposite());

        // Involutive property: opposite(opposite(d)) == d
        for (Direction dir : Direction.values()) {
            assertEquals(dir, dir.opposite().opposite(), "Direction opposite must be an involution for " + dir);
        }
    }

    @Test
    @Tag("tier2")
    @DisplayName("F1-T2-01: Manhattan distance calculation with negative coordinates")
    void testManhattanDistanceWithNegativeCoordinates() {
        Position p1 = new Position(-10, -25);
        Position p2 = new Position(15, 30);

        // |-10 - 15| + |-25 - 30| = 25 + 55 = 80
        assertEquals(80, p1.manhattanDistanceTo(p2));
        assertEquals(80, p2.manhattanDistanceTo(p1));

        // Both in negative quadrant
        Position p3 = new Position(-5, -8);
        Position p4 = new Position(-15, -20);
        // |-5 - (-15)| + |-8 - (-20)| = 10 + 12 = 22
        assertEquals(22, p3.manhattanDistanceTo(p4));
        assertEquals(22, p4.manhattanDistanceTo(p3));
    }

    @Test
    @Tag("tier2")
    @DisplayName("F1-T2-02: Manhattan distance throws NullPointerException on null target")
    void testManhattanDistanceNullTargetThrowsNpe() {
        Position p = new Position(0, 0);
        assertThrows(NullPointerException.class, () -> p.manhattanDistanceTo(null));
    }

    @Test
    @Tag("tier2")
    @DisplayName("F1-T2-03: Position supports integer extreme values without coordinate overflow")
    void testPositionBoundaryValues() {
        Position pMaxMin = new Position(Integer.MAX_VALUE, Integer.MIN_VALUE);
        assertEquals(Integer.MAX_VALUE, pMaxMin.row());
        assertEquals(Integer.MIN_VALUE, pMaxMin.col());

        Position pMinMax = new Position(Integer.MIN_VALUE, Integer.MAX_VALUE);
        assertEquals(Integer.MIN_VALUE, pMinMax.row());
        assertEquals(Integer.MAX_VALUE, pMinMax.col());

        // Identity Manhattan distance works at extremes
        assertEquals(0, pMaxMin.manhattanDistanceTo(pMaxMin));
        assertEquals(0, pMinMax.manhattanDistanceTo(pMinMax));
    }
}
