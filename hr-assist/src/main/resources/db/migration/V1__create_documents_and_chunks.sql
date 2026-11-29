-- V1: HR policy documents and their text chunks.
-- The embedding column is added in a later migration once the
-- embedding model (and therefore vector dimension) is chosen. See ROADMAP D3.

CREATE TABLE documents (
    id            UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    title         VARCHAR(255) NOT NULL,
    file_name     VARCHAR(255) NOT NULL,
    content_type  VARCHAR(100) NOT NULL,
    content_hash  VARCHAR(64)  NOT NULL,
    raw_text      TEXT         NOT NULL,
    status        VARCHAR(20)  NOT NULL,
    chunk_count   INTEGER      NOT NULL DEFAULT 0,
    error_message TEXT,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uq_documents_content_hash UNIQUE (content_hash),
    CONSTRAINT chk_documents_status
        CHECK (status IN ('UPLOADED', 'CHUNKED', 'EMBEDDED', 'FAILED'))
);

CREATE TABLE document_chunks (
    id             UUID        PRIMARY KEY DEFAULT gen_random_uuid(),
    document_id    UUID        NOT NULL REFERENCES documents (id) ON DELETE CASCADE,
    chunk_index    INTEGER     NOT NULL,
    content        TEXT        NOT NULL,
    token_estimate INTEGER     NOT NULL,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),

    CONSTRAINT uq_chunks_document_position UNIQUE (document_id, chunk_index)
);