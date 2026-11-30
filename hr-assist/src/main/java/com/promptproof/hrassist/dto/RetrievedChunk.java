package com.promptproof.hrassist.dto;

import java.util.UUID;

public record RetrievedChunk(
        UUID chunkId,
        UUID documentId,
        String documentTitle,
        int chunkIndex,
        double similarity,
        String content
) {}