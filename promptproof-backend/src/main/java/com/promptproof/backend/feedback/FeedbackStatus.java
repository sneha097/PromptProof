package com.promptproof.backend.feedback;

/** Lifecycle of a feedback item in the review queue. */
public enum FeedbackStatus {
    NEW,        // not reviewed yet
    CONVERTED,  // turned into a regression test case
    DISMISSED   // reviewed, no action needed
}