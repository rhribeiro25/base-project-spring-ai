# Step 6 — PostgreSQL Vector Database

## Goal

Make the Step 5 knowledge index durable and shared by storing chunks, metadata, and embeddings in
PostgreSQL with the pgvector extension. The RAG API and application ports remain unchanged; this
step replaces the process-local storage implementation and adds database lifecycle management.

## Evolution from Step 5

Step 5 proves the complete ingest → embed → retrieve → answer flow with `SimpleVectorStore`, but its
index belongs to one application process and disappears at restart. Step 6 moves the same vector
operations behind the existing `KnowledgeStorePort` into PostgreSQL.

| Step 5 — Process-local RAG | Step 6 — PostgreSQL + pgvector |
| --- | --- |
| Vectors live in application memory | Vectors live in a PostgreSQL volume |
| Restart loses all indexed knowledge | Restart preserves indexed knowledge |
| API replicas have separate indexes | API replicas can share one database |
| Source replacement tracks IDs in memory | Source replacement deletes by persisted metadata |
| Similarity search scans local memory | HNSW cosine index supports approximate nearest-neighbor search |
| No schema lifecycle | Flyway owns extensions, table, and indexes |
| Store replacement is process-local | Delete and insert run in one database transaction |

All Step 1–5 HTTP operations, generated DTOs, domain values, prompt boundaries, retrieval settings,
and source attribution are preserved. The OpenAPI schema does not change.

## What is new

- PostgreSQL 18 with the pgvector extension in Docker Compose;
- a persistent `postgres-data` volume;
- Spring AI's pgvector vector-store starter;
- Flyway-managed `V1__create_vector_store.sql` migration;
- a `vector(768)` embedding column for `nomic-embed-text`;
- an HNSW index using `vector_cosine_ops`;
- a metadata source index for replacement operations;
- `PgVectorKnowledgeStoreAdapter` with transactional source replacement;
- deterministic Testcontainers coverage against a real pgvector database;
- offline test configuration that keeps normal chat tests independent of Docker and Ollama.

## Dimension contract

Embedding dimensions must agree in three places:

| Location | Value |
| --- | --- |
| Ollama `nomic-embed-text` output | 768 |
| `spring.ai.vectorstore.pgvector.dimensions` | 768 |
| Flyway `embedding vector(768)` column | 768 |

Changing the embedding model requires changing the configuration and migration strategy together,
then re-embedding every document. Vectors produced by different models are not comparable.

Spring AI schema initialization is disabled. Flyway is the only schema owner, preventing startup
races and dimension drift between framework-generated and repository-managed DDL.

## Database schema

The migration creates:

```sql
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
```

Flyway records the applied version in `flyway_schema_history`. Future schema changes must use new
versioned migrations; an applied migration must not be edited.

## Transactional source replacement

Re-ingesting a source must not leave a mixture of old and new chunks. The adapter:

1. splits and validates the new document;
2. starts a database transaction;
3. deletes rows whose metadata `source` equals the requested source;
4. embeds and inserts the new chunks;
5. commits only when every operation succeeds.

If embedding or insertion fails, the transaction rolls back and the previous chunks remain
available. A typed `FilterExpressionBuilder` expression is used instead of concatenating caller
input into SQL or a textual filter.

## Sequence diagrams

### Startup and migration

```mermaid
sequenceDiagram
    autonumber
    participant Compose as Docker Compose
    participant DB as PostgreSQL + pgvector
    participant App as Spring Boot API
    participant Flyway
    participant Store as PgVectorStore

    Compose->>DB: Start postgres service
    DB->>DB: Load persistent postgres-data volume
    DB-->>Compose: pg_isready succeeds
    Compose->>App: Start application
    App->>Flyway: Migrate configured datasource
    Flyway->>DB: CREATE EXTENSION vector
    Flyway->>DB: Create vector_store + indexes
    DB-->>Flyway: Migration recorded
    App->>Store: Build store with dimensions=768
    Store->>DB: Validate configured schema/table
    App-->>Compose: /actuator/health = UP
```

### Durable ingestion and retrieval

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as RagApi / Controller
    participant UseCase as RAG application services
    participant Adapter as PgVectorKnowledgeStoreAdapter
    participant Embedding as Ollama EmbeddingModel
    participant DB as PostgreSQL / pgvector
    participant Model as Ollama / Qwen

    Client->>API: POST /api/v1/rag/documents
    API->>UseCase: ingest(document)
    UseCase->>Adapter: replace(document)
    Adapter->>DB: BEGIN + delete source metadata
    Adapter->>Embedding: Embed new chunks (768 floats)
    Embedding-->>Adapter: Chunk vectors
    Adapter->>DB: Insert chunks + metadata + vectors
    DB-->>Adapter: COMMIT
    API-->>Client: 201 {source, chunks}

    Client->>API: POST /api/v1/rag/ask
    API->>UseCase: ask(question)
    UseCase->>Adapter: search(question)
    Adapter->>Embedding: Embed question
    Embedding-->>Adapter: Query vector
    Adapter->>DB: HNSW cosine similarity search
    DB-->>Adapter: Relevant chunks + source metadata
    UseCase->>Model: Generate from bounded retrieved context
    Model-->>UseCase: Grounded answer
    API-->>Client: 200 {answer, sources}
```

## Configuration

| Variable | Default | Purpose |
| --- | --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/ragdb` | JDBC URL used outside Compose |
| `DB_USERNAME` | `rag` | Application database user |
| `DB_PASSWORD` | `rag` | Local-development database password |
| `POSTGRES_DB` | `ragdb` | Compose database name |
| `POSTGRES_USER` | `rag` | Compose database user |
| `POSTGRES_PASSWORD` | `rag` | Compose database password |
| `POSTGRES_PORT` | `5432` | Loopback host port |

The defaults are for local study only. Deployment environments must supply secrets through their
secret-management system and restrict database network access.

## Verification

Complete build:

```bash
./gradlew clean build
```

Real database integration test when Docker is available:

```bash
./gradlew test --tests '*PgVectorKnowledgeStoreIntegrationTest'
```

Run the complete stack and inspect persistence:

```bash
make up

curl -i http://localhost:8080/api/v1/rag/documents \
  -H 'Content-Type: application/json' \
  -d '{"source":"refund-policy","content":"Refund requests are accepted within 30 days when the original receipt is available."}'

docker compose restart app

curl -i http://localhost:8080/api/v1/rag/ask \
  -H 'Content-Type: application/json' \
  -d '{"question":"How long do I have to request a refund?"}'
```

Inspect the migration and indexes:

```bash
docker compose exec postgres psql -U rag -d ragdb -c '\d+ vector_store'
docker compose exec postgres psql -U rag -d ragdb -c 'SELECT version, success FROM flyway_schema_history;'
```

The Testcontainers suite verifies the column dimension, HNSW cosine index, database-backed
retrieval, same-source replacement, and rollback after a simulated embedding failure. It uses a
deterministic 768-dimension embedding model and never calls a live LLM.

## Operations and limitations

- `make down` preserves both Ollama models and PostgreSQL data;
- `docker compose down -v` deletes both named volumes and therefore destroys indexed knowledge;
- changing the embedding model requires a controlled re-index, not only a configuration change;
- HNSW parameters and retrieval thresholds require evaluation against realistic data volumes;
- backups must include the PostgreSQL volume or logical database dumps;
- document authorization and tenant isolation are still not implemented;
- ingestion remains synchronous and should become a background job for large documents.

## Evolution to Step 7

Step 7 adds conversation memory. The vector database answers “which project knowledge is relevant
to this question?”; chat memory answers “what has this user and assistant already discussed?” These
are separate data lifecycles and should not be mixed into one store or prompt boundary.
