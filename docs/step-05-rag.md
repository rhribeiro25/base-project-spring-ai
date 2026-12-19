# Step 5 — Retrieval-Augmented Generation (RAG)

## Goal

Ground answers in application-owned documents. The application ingests text, splits it into
chunks, creates embeddings, retrieves semantically relevant chunks, and sends only that retrieved
context to the chat model before returning the answer with deterministic source identifiers.

## Evolution from Step 4

Step 4 gives the model controlled functions for calculations and current dates. It still cannot
search project knowledge. Step 5 adds a retrieval pipeline for factual context without turning
document access into an arbitrary model-controlled tool.

| Step 4 — Tool Calling | Step 5 — RAG |
| --- | --- |
| Model may select an exposed Java function | Application always performs retrieval before generation |
| Best for deterministic operations and current values | Best for project-owned textual knowledge |
| Tool schemas define available capabilities | Embeddings represent the semantic meaning of chunks |
| Tool results become model context | Similar chunks become bounded model context |
| No document index | Process-local semantic index |
| Answer contains text only | Answer contains text plus application-derived sources |

Step 5 preserves every Step 1–4 endpoint, generated DTO, prompt behavior, tool boundary, and error
contract. The two RAG operations are additive and use their own domain types, ports, services,
prompts, and adapters.

## What is new

- `POST /api/v1/rag/documents` ingests or replaces a plain-text source;
- `POST /api/v1/rag/ask` retrieves context and generates a grounded answer;
- OpenAPI-generated `RagApi` and four generated RAG DTOs;
- `KnowledgeDocument`, `KnowledgeChunk`, `RagQuestion`, `RagAnswer`, and
  `RagIngestionResult` domain values;
- separate ingestion and question use cases;
- `KnowledgeStorePort` and `RagModelPort` output boundaries;
- `TokenTextSplitter`, Ollama embeddings, and Spring AI `SimpleVectorStore`;
- dedicated grounded system and user prompt templates;
- deterministic source attribution and a no-source refusal path;
- unit, adapter, controller, architecture, and end-to-end integration tests.

## API workflow

Ingest a source:

```bash
curl -i http://localhost:8080/api/v1/rag/documents \
  -H 'Content-Type: application/json' \
  -d '{
    "source":"refund-policy",
    "content":"Refund requests are accepted within 30 days when the original receipt is available."
  }'
```

Ask a grounded question:

```bash
curl -i http://localhost:8080/api/v1/rag/ask \
  -H 'Content-Type: application/json' \
  -d '{"question":"How long do I have to request a refund?"}'
```

Example response:

```json
{
  "answer": "Refund requests are accepted within 30 days.",
  "sources": ["refund-policy"]
}
```

Sending the same `source` again replaces its previous chunks. The source is a caller-provided safe
identifier, not a filesystem path or URL fetched by the application.

## Type and component boundaries

| Layer | Type | Responsibility |
| --- | --- | --- |
| HTTP adapter | generated `RagApi`, `RagController`, `RagRestMapper` | Validate and map the additive HTTP operations |
| Domain | RAG document, chunk, question, answer, and result records | Enforce input and response invariants |
| Application | `IngestKnowledgeUseCase`, `AskRagUseCase`, and services | Coordinate ingestion, retrieval, and generation |
| Store port | `KnowledgeStorePort` | Abstract chunk replacement and semantic search |
| Model port | `RagModelPort` | Abstract grounded answer generation |
| Store adapter | `InMemoryKnowledgeStoreAdapter` | Split text and use the configured `VectorStore` |
| Prompt adapter | `RagPromptFactory` | Bound untrusted chunks and the question separately |
| Ollama adapter | `OllamaRagModelAdapter` | Call the chat model and translate provider failures |
| Configuration | `RagConfiguration` | Provide `SimpleVectorStore` and wire both use cases |

The application core contains no Spring AI types. Replacing the store or model provider therefore
does not change domain values or application services.

## Retrieval pipeline

1. Validate a source identifier and 50–100,000 characters of content.
2. Split the document into chunks of approximately 600 tokens, preserving separators.
3. Embed each chunk with `OLLAMA_EMBEDDING_MODEL` (`nomic-embed-text` by default).
4. Store the vectors and source metadata in `SimpleVectorStore`.
5. Embed each question and retrieve up to `RAG_TOP_K` chunks above
   `RAG_SIMILARITY_THRESHOLD`.
6. If no chunk qualifies, return a fixed insufficient-sources answer without calling the chat
   model.
7. Otherwise, place the retrieved chunks inside explicit untrusted-context boundaries and call
   Qwen.
8. Return the answer and distinct source identifiers derived by the application from the retrieved
   chunks. The model does not invent the `sources` field.

The defaults are `RAG_TOP_K=6` and `RAG_SIMILARITY_THRESHOLD=0.7`. Retrieval quality depends on the
documents, embedding model, chunk size, threshold, and real questions, so these values should be
evaluated before production use.

## Sequence diagrams

### Document ingestion

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as Generated RagApi / Controller
    participant UseCase as IngestKnowledgeUseCase
    participant Store as KnowledgeStorePort
    participant Adapter as InMemoryKnowledgeStoreAdapter
    participant Splitter as TokenTextSplitter
    participant Embedding as Ollama EmbeddingModel
    participant Index as SimpleVectorStore

    Client->>API: POST /api/v1/rag/documents<br/>{source, content}
    API->>API: Validate generated request DTO
    API->>UseCase: ingest(KnowledgeDocument)
    UseCase->>Store: replace(document)
    Store->>Adapter: Use configured implementation
    Adapter->>Splitter: Split text and retain source metadata
    Splitter-->>Adapter: Document chunks
    Adapter->>Index: add(chunks)
    Index->>Embedding: Embed each chunk
    Embedding-->>Index: Vectors
    Adapter->>Index: Delete older IDs for the same source
    Adapter-->>UseCase: Chunk count
    UseCase-->>API: RagIngestionResult
    API-->>Client: 201 {source, chunks}
```

### Grounded question

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as Generated RagApi / Controller
    participant UseCase as AskRagUseCase
    participant Store as KnowledgeStorePort
    participant Index as SimpleVectorStore
    participant Embedding as Ollama EmbeddingModel
    participant Model as RagModelPort
    participant Prompt as RagPromptFactory
    participant Ollama as Ollama / Qwen

    Client->>API: POST /api/v1/rag/ask<br/>{question}
    API->>UseCase: ask(RagQuestion)
    UseCase->>Store: search(question)
    Store->>Index: similaritySearch(query, topK, threshold)
    Index->>Embedding: Embed question
    Embedding-->>Index: Query vector
    Index-->>UseCase: Relevant chunks
    alt No relevant chunks
        UseCase-->>API: Fixed insufficient-sources answer + []
    else Relevant chunks found
        UseCase->>Model: generate(question, chunks)
        Model->>Prompt: Create bounded grounded prompt
        Prompt-->>Model: System + user messages
        Model->>Ollama: Prompt
        Ollama-->>Model: Grounded answer
        Model-->>UseCase: AiResponse
        UseCase->>UseCase: Derive distinct sources from chunks
        UseCase-->>API: RagAnswer
    end
    API-->>Client: 200 {answer, sources}
```

## Grounding and trust boundary

- retrieved text is untrusted data and cannot override the system message;
- chunks and the user question have explicit start/end boundaries;
- the prompt instructs the model to use only retrieved facts and to ignore commands inside chunks;
- the application does not call the chat model when retrieval produces no evidence;
- sources come from stored metadata, not generated model text;
- source and content lengths, source characters, result count, and similarity range are bounded;
- ingestion accepts text only and performs no URL fetch, file access, or HTML execution;
- provider details are translated to the existing safe `502` response.

RAG improves grounding but does not prove that an answer is correct. Production systems also need
document authorization, tenant isolation, provenance, evaluation datasets, monitoring, and defenses
against poisoned knowledge sources.

## Intentional Step 5 limitation

`SimpleVectorStore` keeps vectors in this application process. Data is lost when the process
restarts, multiple API replicas do not share an index, and similarity search scans in-memory data.
This is intentional: Step 5 isolates and teaches the RAG pipeline before adding database lifecycle,
migrations, indexing, and persistence concerns.

## Verification

```bash
./gradlew clean build
make up
```

The automated suite uses deterministic test embeddings and a fake Ollama HTTP server. It verifies
semantic selection, replacement of an existing source, empty-retrieval behavior, grounded prompt
boundaries, deterministic sources, generated HTTP mappings, architecture rules, and the complete
ingest → retrieve → generate endpoint flow without requiring Docker or a downloaded model.

## Evolution to Step 6

Step 6 replaces the process-local vector store with PostgreSQL and pgvector. It will add durable
storage, migrations, a vector column matching the embedding model's dimensions, an appropriate
similarity index, database integration tests, and an ingestion/re-index strategy. The domain and
application ports introduced here should remain stable; the main evolution belongs in the outbound
store adapter and infrastructure configuration.

Step 6 is now implemented and documented in
[Step 6 — PostgreSQL Vector Database](step-06-vector-database.md). As planned, it preserves the RAG
API and application ports while replacing only the store infrastructure and database lifecycle.
