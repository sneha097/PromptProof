package com.promptproof.hrassist.dto;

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
            AnswerOutcome outcome
    ) {}
}