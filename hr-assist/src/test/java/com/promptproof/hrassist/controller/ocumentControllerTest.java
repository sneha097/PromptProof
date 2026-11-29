package com.promptproof.hrassist.controller;

import com.promptproof.hrassist.dto.DocumentResponse;
import com.promptproof.hrassist.entity.DocumentStatus;
import com.promptproof.hrassist.exception.DocumentNotFoundException;
import com.promptproof.hrassist.exception.DuplicateDocumentException;
import com.promptproof.hrassist.exception.UnsupportedFileTypeException;
import com.promptproof.hrassist.service.DocumentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DocumentController.class)
class DocumentControllerTest {

    private static final String DOCS_URL = "/api/v1/documents";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentService documentService;

    private static MockMultipartFile markdownFile() {
        return new MockMultipartFile("file", "leave-policy.md", "text/markdown",
                "# Leave Policy\n\nEmployees receive 24 days.".getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void upload_validFile_returns201WithLocationHeader() throws Exception {
        UUID id = UUID.randomUUID();
        when(documentService.upload(any(), any())).thenReturn(new DocumentResponse(
                id, "Leave Policy", "leave-policy.md", "text/markdown",
                DocumentStatus.CHUNKED, 1, Instant.parse("2026-11-30T10:00:00Z")));

        mockMvc.perform(multipart(DOCS_URL).file(markdownFile()))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith(DOCS_URL + "/" + id)))
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("CHUNKED"))
                .andExpect(jsonPath("$.chunkCount").value(1));
    }

    @Test
    void upload_duplicate_returns409WithExistingId() throws Exception {
        UUID existingId = UUID.randomUUID();
        when(documentService.upload(any(), any())).thenThrow(new DuplicateDocumentException(existingId));

        mockMvc.perform(multipart(DOCS_URL).file(markdownFile()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Duplicate document"))
                .andExpect(jsonPath("$.existingDocumentId").value(existingId.toString()));
    }

    @Test
    void upload_unsupportedType_returns415() throws Exception {
        when(documentService.upload(any(), any()))
                .thenThrow(new UnsupportedFileTypeException("pdf", Set.of("md", "txt")));

        mockMvc.perform(multipart(DOCS_URL).file(markdownFile()))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.detail").value("Unsupported file type '.pdf'. Supported types: .md, .txt"));
    }

    @Test
    void upload_withoutFilePart_returns400() throws Exception {
        mockMvc.perform(multipart(DOCS_URL))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(documentService);
    }

    @Test
    void getChunks_unknownDocument_returns404() throws Exception {
        UUID id = UUID.randomUUID();
        when(documentService.getChunks(id)).thenThrow(new DocumentNotFoundException(id));

        mockMvc.perform(get(DOCS_URL + "/" + id + "/chunks"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.title").value("Document not found"));
    }

    @Test
    void getChunks_invalidUuid_returns400() throws Exception {
        mockMvc.perform(get(DOCS_URL + "/not-a-uuid/chunks"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Invalid parameter"));

        verifyNoInteractions(documentService);
    }
}