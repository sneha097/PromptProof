package com.promptproof.backend.comparison;

/** How one case moved between two runs. Declaration order = display order (most important first). */
public enum ChangeType {
    REGRESSION,     // passed before, fails now
    FIX,            // failed before, passes now
    STILL_FAILING,  // failed in both runs
    STILL_PASSING,  // passed in both runs
    INCONCLUSIVE,   // an ERROR on either side: quality cannot be compared
    ADDED,          // only in the newer run
    REMOVED         // only in the baseline run
}