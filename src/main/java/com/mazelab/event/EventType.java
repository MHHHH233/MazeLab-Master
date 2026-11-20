package com.mazelab.event;

/**
 * Represents the distinct types of discrete exploration events emitted during pathfinding search.
 */
public enum EventType {
    /**
     * A candidate cell has been discovered and added to the search frontier (queue, stack, or open set).
     */
    FRONTIER_ADDED,

    /**
     * A cell has been removed from the search frontier and is being expanded/evaluated.
     */
    CELL_EXPLORED,

    /**
     * The goal cell has been reached and the complete solution path reconstructed.
     */
    PATH_FOUND,

    /**
     * The search frontier was exhausted without discovering a traversable path to the goal.
     */
    NO_PATH_FOUND
}
