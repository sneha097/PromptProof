package com.promptproof.hrassist.dto;

import com.promptproof.hrassist.entity.Document;
import com.promptproof.hrassist.entity.DocumentStatus;

import java.time.Instant;
import java.util.UUID;

public record DocumentResponse(
        UUID id,
        String title,
        String fileName,
        String contentType,
        DocumentStatus status,
        int chunkCount,
        Instant createdAt
) {
    public static DocumentResponse from(Document document) {
        return new DocumentResponse(
                document.getId(),
                document.getTitle(),
                document.getFileName(),
                document.getContentType(),
                document.getStatus(),
                document.getChunkCount(),
                document.getCreatedAt());
    }
}