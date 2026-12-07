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
        return searchWithTimings(question, limit).chunks();
    }

    /** Same search, with the two stages timed separately: calling the embedding model vs querying pgvector. */
    public TimedSearch searchWithTimings(String question, int limit) {
        long started = System.nanoTime();
        float[] queryVector = embeddingClient.embedQuery(question);
        long embedded = System.nanoTime();
        List<RetrievedChunk> chunks = repository.findMostSimilar(queryVector, embeddingClient.embeddingModel(), limit);
        long searched = System.nanoTime();
        return new TimedSearch(chunks, (embedded - started) / 1_000_000, (searched - embedded) / 1_000_000);
    }

    public record TimedSearch(List<RetrievedChunk> chunks, long embeddingMs, long searchMs) {}
}