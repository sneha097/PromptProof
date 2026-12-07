package com.promptproof.hrassist.dto;

import com.promptproof.hrassist.rag.PromptBuilder;

import java.util.List;

public record ChatResponse(
        String answer,
        List<Source> sources,
        Metadata metadata
) {

    public record Source(
            String document,
            int chunkIndex,
            double similarity,
            String content
    ) {}

    public record Metadata(
            String model,
            long latencyMs,
            int retrievedChunks,
            Integer promptTokens,
            Integer completionTokens,
            AnswerOutcome outcome,
            String promptVersion
    ) {
        /** Existing callers keep working; the current prompt version is filled in automatically. */
        public Metadata(String model, long latencyMs, int retrievedChunks, Integer promptTokens,
                        Integer completionTokens, AnswerOutcome outcome) {
            this(model, latencyMs, retrievedChunks, promptTokens, completionTokens, outcome, PromptBuilder.VERSION);
        }
    }
}