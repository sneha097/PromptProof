package com.promptproof.hrassist.controller;

import com.promptproof.hrassist.dto.EmbeddingRunResult;
import com.promptproof.hrassist.service.EmbeddingService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/embeddings")
public class EmbeddingController {

    private final EmbeddingService embeddingService;

    public EmbeddingController(EmbeddingService embeddingService) {
        this.embeddingService = embeddingService;
    }

    @PostMapping("/refresh")
    public EmbeddingRunResult refresh() {
        return embeddingService.embedPendingChunks();
    }
}