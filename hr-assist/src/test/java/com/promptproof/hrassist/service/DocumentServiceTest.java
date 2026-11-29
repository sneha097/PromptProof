package com.promptproof.hrassist.service;

import com.promptproof.hrassist.dto.DocumentResponse;
import com.promptproof.hrassist.entity.Document;
import com.promptproof.hrassist.entity.DocumentChunk;
import com.promptproof.hrassist.entity.DocumentStatus;
import com.promptproof.hrassist.exception.DuplicateDocumentException;
import com.promptproof.hrassist.exception.InvalidDocumentException;
import com.promptproof.hrassist.exception.UnsupportedFileTypeException;
import com.promptproof.hrassist.ingestion.ChunkingProperties;
import com.promptproof.hrassist.ingestion.TextChunker;
import com.promptproof.hrassist.repository.DocumentChunkRepository;
import com.promptproof.hrassist.repository.DocumentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private DocumentChunkRepository chunkRepository;

    @Captor
    private ArgumentCaptor<List<DocumentChunk>> chunksCaptor;

    @Captor
    private ArgumentCaptor<Document> documentCaptor;

    private DocumentService service;

    @BeforeEach
    void setUp() {
        TextChunker chunker = new TextChunker(new ChunkingProperties(200, 40));
        service = new DocumentService(documentRepository, chunkRepository, chunker);
    }

    private static MockMultipartFile file(String name, String content) {
        return new MockMultipartFile("file", name, "text/plain", content.getBytes(StandardCharsets.UTF_8));
    }

    private void stubSuccessfulSave() {
        when(documentRepository.findByContentHash(anyString())).thenReturn(Optional.empty());
        when(documentRepository.save(any(Document.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void upload_validMarkdown_savesDocumentAndOrderedChunks() {
        stubSuccessfulSave();
        String text = "# Leave Policy\n\n" + "Employees receive 24 days of annual leave. ".repeat(10);

        DocumentResponse response = service.upload(file("leave-policy.md", text), null);

        assertThat(response.title()).isEqualTo("Leave Policy");
        assertThat(response.contentType()).isEqualTo("text/markdown");
        assertThat(response.status()).isEqualTo(DocumentStatus.CHUNKED);
        assertThat(response.chunkCount()).isGreaterThan(1);

        verify(chunkRepository).saveAll(chunksCaptor.capture());
        assertThat(chunksCaptor.getValue())
                .hasSize(response.chunkCount())
                .extracting(DocumentChunk::getChunkIndex)
                .startsWith(0)
                .isSorted();
    }

    @Test
    void upload_unsupportedExtension_isRejectedBeforeAnyDatabaseCall() {
        assertThatThrownBy(() -> service.upload(file("policy.pdf", "%PDF-1.7"), null))
                .isInstanceOf(UnsupportedFileTypeException.class)
                .hasMessageContaining(".pdf");

        verifyNoInteractions(documentRepository, chunkRepository);
    }

    @Test
    void upload_duplicateContent_isRejectedWithExistingId() {
        UUID existingId = UUID.randomUUID();
        Document existing = mock(Document.class);
        when(existing.getId()).thenReturn(existingId);
        when(documentRepository.findByContentHash(anyString())).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.upload(file("leave-policy.md", "Some policy text."), null))
                .isInstanceOf(DuplicateDocumentException.class)
                .extracting(ex -> ((DuplicateDocumentException) ex).getExistingDocumentId())
                .isEqualTo(existingId);

        verify(documentRepository, never()).save(any());
        verifyNoInteractions(chunkRepository);
    }

    @Test
    void upload_whitespaceOnlyFile_isRejected() {
        assertThatThrownBy(() -> service.upload(file("empty.md", "   \n  "), null))
                .isInstanceOf(InvalidDocumentException.class)
                .hasMessageContaining("no text");
    }

    @Test
    void upload_stripsUtf8Bom_beforeStoring() {
        stubSuccessfulSave();

        service.upload(file("policy.txt", "\uFEFFHello policy."), "Policy");

        verify(documentRepository).save(documentCaptor.capture());
        assertThat(documentCaptor.getValue().getRawText()).isEqualTo("Hello policy.");
    }
}