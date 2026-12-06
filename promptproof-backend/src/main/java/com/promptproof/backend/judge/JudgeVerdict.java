package com.promptproof.backend.judge;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** The judge model's structured answer, parsed from its JSON output. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record JudgeVerdict(Label verdict, double score, String reasoning) {

    public enum Label {
        CORRECT,
        PARTIALLY_CORRECT,
        INCORRECT
    }
}