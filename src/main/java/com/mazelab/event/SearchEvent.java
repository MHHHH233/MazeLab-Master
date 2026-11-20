package com.mazelab.event;

import com.mazelab.model.Position;

import java.util.List;
import java.util.Objects;

/**
 * An immutable discrete search exploration event recorded during algorithm traversal.
 *
 * @param stepIndex the 0-based strictly increasing sequence counter
 * @param type      the specific EventType representing this search transition
 * @param position  the cell position involved in this event (null only for NO_PATH_FOUND if position is omitted)
 * @param path      the reconstructed solution path (non-null and defensively copied only for PATH_FOUND)
 */
public record SearchEvent(
    long stepIndex,
    EventType type,
    Position position,
    List<Position> path
) {

    /**
     * Canonical compact constructor enforcing invariants and defensive copying.
     */
    public SearchEvent {
        if (stepIndex < 0) {
            throw new IllegalArgumentException("stepIndex cannot be negative, got: " + stepIndex);
        }
        Objects.requireNonNull(type, "EventType cannot be null");
        path = (path != null) ? List.copyOf(path) : null;
    }

    /**
     * Factory method creating a FRONTIER_ADDED event.
     *
     * @param step the sequence index
     * @param pos  the position added to the frontier
     * @return the constructed SearchEvent
     */
    public static SearchEvent frontierAdded(long step, Position pos) {
        Objects.requireNonNull(pos, "Position cannot be null");
        return new SearchEvent(step, EventType.FRONTIER_ADDED, pos, null);
    }

    /**
     * Factory method creating a CELL_EXPLORED event.
     *
     * @param step the sequence index
     * @param pos  the position popped from frontier and expanded
     * @return the constructed SearchEvent
     */
    public static SearchEvent cellExplored(long step, Position pos) {
        Objects.requireNonNull(pos, "Position cannot be null");
        return new SearchEvent(step, EventType.CELL_EXPLORED, pos, null);
    }

    /**
     * Factory method creating a PATH_FOUND event with explicit terminal position and path.
     *
     * @param step the sequence index
     * @param pos  the goal position
     * @param path the ordered list of positions from start to goal
     * @return the constructed SearchEvent
     */
    public static SearchEvent pathFound(long step, Position pos, List<Position> path) {
        return new SearchEvent(step, EventType.PATH_FOUND, pos, path);
    }

    /**
     * Factory method creating a PATH_FOUND event with path, inferring position from the last step.
     *
     * @param step the sequence index
     * @param path the ordered list of positions from start to goal
     * @return the constructed SearchEvent
     */
    public static SearchEvent pathFound(long step, List<Position> path) {
        Position pos = (path != null && !path.isEmpty()) ? path.get(path.size() - 1) : null;
        return new SearchEvent(step, EventType.PATH_FOUND, pos, path);
    }

    /**
     * Factory method creating a NO_PATH_FOUND terminal event.
     *
     * @param step the sequence index
     * @return the constructed SearchEvent
     */
    public static SearchEvent noPathFound(long step) {
        return new SearchEvent(step, EventType.NO_PATH_FOUND, null, null);
    }
}
