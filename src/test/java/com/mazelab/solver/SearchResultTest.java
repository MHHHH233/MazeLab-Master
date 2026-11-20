package com.mazelab.solver;

import com.mazelab.event.EventType;
import com.mazelab.event.SearchEvent;
import com.mazelab.model.Position;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SearchResultTest {

    @Test
    @DisplayName("SearchResult record fields, defensive copies and helper calculations")
    void testSearchResultRecordProperties() {
        Position p1 = new Position(1, 1);
        Position p2 = new Position(1, 2);
        Position p3 = new Position(1, 3);
        List<Position> mutablePath = new ArrayList<>(List.of(p1, p2, p3));

        List<SearchEvent> mutableEvents = new ArrayList<>(List.of(
            SearchEvent.frontierAdded(0, p1),
            SearchEvent.cellExplored(1, p1),
            SearchEvent.pathFound(2, p3, mutablePath)
        ));

        SearchResult result = new SearchResult(
            AlgorithmType.BFS,
            true,
            mutablePath,
            1,
            1,
            2_500_000L,
            mutableEvents
        );

        assertEquals(AlgorithmType.BFS, result.algorithm());
        assertTrue(result.pathFound());
        assertEquals(2, result.getPathLength(), "3-cell path has length 2 steps");
        assertEquals(2.5, result.getDurationMillis(), 1e-6);
        assertEquals(1, result.exploredCount());
        assertEquals(1, result.frontierCount());
        assertEquals(2_500_000L, result.durationNanos());

        // Defensive copy checks: mutating source lists does not alter SearchResult
        mutablePath.add(new Position(1, 4));
        assertEquals(3, result.path().size(), "SearchResult path must be defensively copied");

        mutableEvents.add(SearchEvent.noPathFound(3));
        assertEquals(3, result.events().size(), "SearchResult events must be defensively copied");

        // Immutable collection checks
        assertThrows(UnsupportedOperationException.class, () -> result.path().add(new Position(2, 2)));
        assertThrows(UnsupportedOperationException.class, () -> result.events().add(SearchEvent.noPathFound(4)));
    }

    @Test
    @DisplayName("SearchResult with null path returns getPathLength() == 0 and empty/null path handling")
    void testSearchResultWithNullPath() {
        SearchResult result = new SearchResult(
            AlgorithmType.ASTAR,
            false,
            null,
            0,
            0,
            100_000L,
            null
        );

        assertFalse(result.pathFound());
        assertNull(result.path());
        assertEquals(0, result.getPathLength());
        assertNotNull(result.events());
        assertTrue(result.events().isEmpty());
    }

    @Test
    @DisplayName("Algorithm cannot be null")
    void testNullAlgorithmThrows() {
        assertThrows(NullPointerException.class, () -> new SearchResult(
            null,
            false,
            List.of(),
            0,
            0,
            100L,
            List.of()
        ));
    }
}
