package com.promptproof.hrassist.service;

import com.promptproof.hrassist.ai.EmbeddingClient;
import com.promptproof.hrassist.dto.RetrievedChunk;
import com.promptproof.hrassist.repository.ChunkEmbeddingRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class RetrievalService {

    private final EmbeddingClient embeddingClient;
    private final ChunkEmbeddingRepository repository;

    public RetrievalService(EmbeddingClient embeddingClient, ChunkEmbeddingRepository repository) {
        this.embeddingClient = embeddingClient;
        this.repository = repository;
    }

    public List<RetrievedChunk> search(String question, int limit) {
        float[] queryVector = embeddingClient.embedQuery(question);
        return repository.findMostSimilar(queryVector, embeddingClient.embeddingModel(), limit);
    }
}