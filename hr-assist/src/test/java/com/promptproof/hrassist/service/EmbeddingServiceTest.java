package com.promptproof.hrassist.service;

import com.promptproof.hrassist.ai.EmbeddingClient;
import com.promptproof.hrassist.dto.EmbeddingRunResult;
import com.promptproof.hrassist.repository.ChunkEmbeddingRepository;
import com.promptproof.hrassist.repository.ChunkEmbeddingRepository.PendingChunk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionOperations;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmbeddingServiceTest {

    @Mock
    private EmbeddingClient embeddingClient;

    @Mock
    private ChunkEmbeddingRepository repository;

    private EmbeddingService service;

    @BeforeEach
    void setUp() {
        service = new EmbeddingService(embeddingClient, repository, TransactionOperations.withoutTransaction());
    }

    @Test
    void embedsPendingChunks_savesVectors_andMarksDocuments() {
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        List<float[]> vectors = List.of(new float[]{1f, 0f, 0f}, new float[]{0f, 1f, 0f});

        when(embeddingClient.embeddingModel()).thenReturn("embed-model");
        when(embeddingClient.dimensions()).thenReturn(3);
        when(repository.findChunksNeedingEmbedding("embed-model")).thenReturn(List.of(
                new PendingChunk(first, "Leave Policy", "24 days"),
                new PendingChunk(second, "Exit Policy", "60 days")));
        when(embeddingClient.embedDocuments(anyList())).thenReturn(vectors);
        when(repository.markFullyEmbeddedDocuments("embed-model")).thenReturn(2);

        EmbeddingRunResult result = service.embedPendingChunks();

        assertThat(result.chunksEmbedded()).isEqualTo(2);
        assertThat(result.documentsMarkedEmbedded()).isEqualTo(2);
        assertThat(result.dimensions()).isEqualTo(3);
        verify(repository).saveEmbeddings(List.of(first, second), vectors, "embed-model");
    }

    @Test
    void nothingPending_makesNoApiCall() {
        when(embeddingClient.embeddingModel()).thenReturn("embed-model");
        when(repository.findChunksNeedingEmbedding("embed-model")).thenReturn(List.of());

        EmbeddingRunResult result = service.embedPendingChunks();

        assertThat(result.chunksEmbedded()).isZero();
        verify(embeddingClient, never()).embedDocuments(anyList());
    }
}