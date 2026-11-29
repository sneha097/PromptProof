package com.promptproof.hrassist.service;

import com.promptproof.hrassist.dto.ChunkResponse;
import com.promptproof.hrassist.dto.DocumentResponse;
import com.promptproof.hrassist.entity.Document;
import com.promptproof.hrassist.entity.DocumentChunk;
import com.promptproof.hrassist.exception.DocumentNotFoundException;
import com.promptproof.hrassist.exception.DuplicateDocumentException;
import com.promptproof.hrassist.exception.InvalidDocumentException;
import com.promptproof.hrassist.exception.UnsupportedFileTypeException;
import com.promptproof.hrassist.ingestion.TextChunker;
import com.promptproof.hrassist.repository.DocumentChunkRepository;
import com.promptproof.hrassist.repository.DocumentRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class DocumentService {

    private static final Map<String, String> SUPPORTED_TYPES = Map.of(
            "md", "text/markdown",
            "txt", "text/plain");
    private static final int MAX_NAME_LENGTH = 255;

    private final DocumentRepository documentRepository;
    private final DocumentChunkRepository chunkRepository;
    private final TextChunker textChunker;

    public DocumentService(DocumentRepository documentRepository,
                           DocumentChunkRepository chunkRepository,
                           TextChunker textChunker) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
        this.textChunker = textChunker;
    }

    @Transactional
    public DocumentResponse upload(MultipartFile file, String requestedTitle) {
        if (file == null || file.isEmpty()) {
            throw new InvalidDocumentException("The uploaded file is empty");
        }

        String fileName = cleanFileName(file.getOriginalFilename());
        String extension = extensionOf(fileName);
        String contentType = SUPPORTED_TYPES.get(extension);
        if (contentType == null) {
            throw new UnsupportedFileTypeException(extension, SUPPORTED_TYPES.keySet());
        }

        String text = TextChunker.normalize(decodeUtf8(readBytes(file)));
        if (text.isBlank()) {
            throw new InvalidDocumentException("The uploaded file contains no text");
        }

        String contentHash = sha256Hex(text);
        documentRepository.findByContentHash(contentHash).ifPresent(existing -> {
            throw new DuplicateDocumentException(existing.getId());
        });

        Document document = documentRepository.save(new Document(
                resolveTitle(requestedTitle, fileName), fileName, contentType, contentHash, text));

        List<String> pieces = textChunker.chunk(text);
        List<DocumentChunk> chunks = new ArrayList<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            String piece = pieces.get(i);
            chunks.add(new DocumentChunk(document, i, piece, TextChunker.estimateTokens(piece)));
        }
              chunkRepository.saveAll(chunks);
        document.markChunked(chunks.size());

        // Force the INSERT/UPDATE now so database-generated values (createdAt)
        // are populated before we build the response, and constraint
        // violations surface here rather than at commit.
        documentRepository.flush();

        return DocumentResponse.from(document);
    }
    @Transactional(readOnly = true)
    public List<DocumentResponse> listDocuments() {
        return documentRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream()
                .map(DocumentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public DocumentResponse getDocument(UUID id) {
        return documentRepository.findById(id)
                .map(DocumentResponse::from)
                .orElseThrow(() -> new DocumentNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public List<ChunkResponse> getChunks(UUID documentId) {
        if (!documentRepository.existsById(documentId)) {
            throw new DocumentNotFoundException(documentId);
        }
        return chunkRepository.findByDocumentIdOrderByChunkIndexAsc(documentId)
                .stream()
                .map(ChunkResponse::from)
                .toList();
    }

    @Transactional
    public void deleteDocument(UUID id) {
        if (!documentRepository.existsById(id)) {
            throw new DocumentNotFoundException(id);
        }
        documentRepository.deleteById(id); // chunks removed by ON DELETE CASCADE
    }

    // ---------- helpers ----------

    private static String cleanFileName(String original) {
        if (original == null || original.isBlank()) {
            throw new InvalidDocumentException("The uploaded file has no name");
        }
        String normalized = original.replace('\\', '/');
        String name = normalized.substring(normalized.lastIndexOf('/') + 1).strip();
        if (name.isEmpty()) {
            throw new InvalidDocumentException("The uploaded file has no name");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            throw new InvalidDocumentException("File name must be at most 255 characters");
        }
        return name;
    }

    private static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static byte[] readBytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read uploaded file", e);
        }
    }

    private static String decodeUtf8(byte[] bytes) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes))
                    .toString();
            return text.startsWith("\uFEFF") ? text.substring(1) : text; // strip BOM
        } catch (CharacterCodingException e) {
            throw new InvalidDocumentException("File must be UTF-8 encoded text");
        }
    }

    private static String sha256Hex(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static String resolveTitle(String requestedTitle, String fileName) {
        String title = (requestedTitle != null && !requestedTitle.isBlank())
                ? requestedTitle.strip()
                : titleFromFileName(fileName);
        if (title.length() > MAX_NAME_LENGTH) {
            throw new InvalidDocumentException("Title must be at most 255 characters");
        }
        return title;
    }

    private static String titleFromFileName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        StringBuilder title = new StringBuilder();
        for (String word : base.replace('-', ' ').replace('_', ' ').strip().split("\\s+")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!title.isEmpty()) {
                title.append(' ');
            }
            title.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return title.isEmpty() ? fileName : title.toString();
    }
}