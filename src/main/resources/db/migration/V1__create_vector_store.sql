CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE vector_store (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    content TEXT NOT NULL,
    metadata JSON NOT NULL,
    embedding vector(768) NOT NULL
);

CREATE INDEX vector_store_embedding_hnsw_idx
    ON vector_store USING hnsw (embedding vector_cosine_ops);

CREATE INDEX vector_store_source_idx
    ON vector_store ((metadata ->> 'source'));
