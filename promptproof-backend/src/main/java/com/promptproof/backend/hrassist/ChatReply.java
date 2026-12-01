package com.promptproof.backend.hrassist;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/** PromptProof's own view of HR Assist's chat response: only the fields it evaluates. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record ChatReply(String answer, List<Source> sources, Metadata metadata) {

    public String outcome() {
        return metadata == null ? null : metadata.outcome();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Source(String document, Integer chunkIndex, Double similarity) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Metadata(String model, Long latencyMs, Integer retrievedChunks,
                           Integer promptTokens, Integer completionTokens, String outcome) {
    }
}