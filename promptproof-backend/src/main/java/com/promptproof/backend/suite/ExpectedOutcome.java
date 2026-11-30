package com.promptproof.backend.suite;

/** Mirrors HR Assist's AnswerOutcome. Duplicated on purpose: the services share a JSON contract, not code. */
public enum ExpectedOutcome {
    ANSWERED,
    NO_RELEVANT_CONTEXT,
    BLOCKED
}