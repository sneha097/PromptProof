-- V2: vector embeddings for chunks (ROADMAP D3: added once the embedding model was chosen).
-- Model: gemini-embedding-2, 768 dimensions (ROADMAP D10).
SET search_path TO hr_assist, public;

ALTER TABLE document_chunks
    ADD COLUMN embedding       vector(768),
    ADD COLUMN embedding_model VARCHAR(100),
    ADD COLUMN embedded_at     TIMESTAMPTZ;

-- Approximate nearest-neighbour index for cosine distance.
CREATE INDEX idx_chunks_embedding_hnsw
    ON document_chunks USING hnsw (embedding vector_cosine_ops);