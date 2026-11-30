package com.promptproof.hrassist.dto;

public record EmbeddingRunResult(
        String model,
        int dimensions,
        int chunksEmbedded,
        int documentsMarkedEmbedded,
        long durationMs
) {}