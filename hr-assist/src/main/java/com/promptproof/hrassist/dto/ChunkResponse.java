package com.promptproof.hrassist.dto;

import com.promptproof.hrassist.entity.DocumentChunk;

import java.util.UUID;

public record ChunkResponse(
        UUID id,
        int chunkIndex,
        int charCount,
        int tokenEstimate,
        String content
) {
    public static ChunkResponse from(DocumentChunk chunk) {
        return new ChunkResponse(
                chunk.getId(),
                chunk.getChunkIndex(),
                chunk.getContent().length(),
                chunk.getTokenEstimate(),
                chunk.getContent());
    }
}