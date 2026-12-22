package com.um.rainguard.data.model;

/** Shared by all modules. Never type categories as free strings. */
public enum ReportCategory {
    CLOGGED_DRAIN,   // UI: Clogged
    STAGNANT_WATER,  // UI: Stagnant water
    OVERFLOW,        // UI: Overflow
    SEDIMENT,        // UI: Sediment
    FLOODED_ROAD,    // UI: Flooded road
    FALLEN_TREE,     // UI: Fallen tree
    BLOCKED_ROAD,    // UI: Blocked road (FR1.1)
    OTHER
}
