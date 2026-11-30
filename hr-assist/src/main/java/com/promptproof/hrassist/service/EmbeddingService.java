package com.promptproof.hrassist.service;

import com.promptproof.hrassist.ai.EmbeddingClient;
import com.promptproof.hrassist.dto.EmbeddingRunResult;
import com.promptproof.hrassist.repository.ChunkEmbeddingRepository;
import com.promptproof.hrassist.repository.ChunkEmbeddingRepository.PendingChunk;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionOperations;

import java.util.List;
import java.util.UUID;

@Service
public class EmbeddingService {

    private static final int BATCH_SIZE = 50;

    private final EmbeddingClient embeddingClient;
    private final ChunkEmbeddingRepository repository;
    private final TransactionOperations transactions;

    public EmbeddingService(EmbeddingClient embeddingClient,
                            ChunkEmbeddingRepository repository,
                            TransactionOperations transactions) {
        this.embeddingClient = embeddingClient;
        this.repository = repository;
        this.transactions = transactions;
    }

    public EmbeddingRunResult embedPendingChunks() {
        long start = System.nanoTime();
        String model = embeddingClient.embeddingModel();
        List<PendingChunk> pending = repository.findChunksNeedingEmbedding(model);

        int embedded = 0;
        for (int from = 0; from < pending.size(); from += BATCH_SIZE) {
            List<PendingChunk> batch = pending.subList(from, Math.min(pending.size(), from + BATCH_SIZE));

            // 1. Slow network call, made OUTSIDE any database transaction
            List<float[]> vectors = embeddingClient.embedDocuments(batch.stream()
                    .map(c -> new EmbeddingClient.DocumentText(c.documentTitle(), c.content()))
                    .toList());

            // 2. Short transaction just for writing this batch
            List<UUID> ids = batch.stream().map(PendingChunk::chunkId).toList();
            transactions.executeWithoutResult(status -> repository.saveEmbeddings(ids, vectors, model));
            embedded += batch.size();
        }

        Integer documentsReady = transactions.execute(status -> repository.markFullyEmbeddedDocuments(model));
        long durationMs = (System.nanoTime() - start) / 1_000_000;
        return new EmbeddingRunResult(model, embeddingClient.dimensions(), embedded,
                documentsReady == null ? 0 : documentsReady, durationMs);
    }
}