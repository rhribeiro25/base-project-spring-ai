# Build and testing

## Complete verification

Use JDK 25 when running Gradle on the host:

```bash
./gradlew clean build
```

This command validates and generates the OpenAPI contract, compiles the application, executes the
test suite, verifies architectural rules, and creates the executable JAR.

## Focused commands

```bash
./gradlew test
./gradlew openApiValidate
./gradlew openApiGenerate
./gradlew test --tests '*ChatControllerTest'
./gradlew test --tests '*Rag*' --tests '*Knowledge*'
./gradlew test --tests '*PgVectorKnowledgeStoreIntegrationTest'
./gradlew test --tests '*Conversation*' --tests '*MemoryConfigurationTest'
./gradlew test --tests '*Mcp*' --tests '*AssistantCapabilities*'
```

## Test scope

The suite covers:

- domain invariants and the application use case;
- HTTP validation, successful responses, and errors;
- OpenAPI generation and generated contract usage;
- static contract availability and Swagger UI configuration;
- system and user prompt rendering;
- untrusted context and question boundaries;
- structured model-output conversion and domain invariants;
- malformed structured output translation to a safe `502` response;
- deterministic arithmetic and date tool behavior, including rejected inputs;
- MCP protocol initialization, exact tool discovery, schemas, safety hints, and structured output;
- MCP structural and semantic error mapping plus successful session reuse after a rejected call;
- the complete fake-Ollama tool-call loop and endpoint tool isolation;
- RAG domain invariants and application orchestration;
- deterministic chunk embeddings, semantic retrieval, and same-source replacement;
- a real pgvector Testcontainers migration with `vector(768)` and HNSW cosine index assertions;
- transactional rollback that preserves old chunks when replacement embedding fails;
- the no-retrieval path, which returns a fixed response without calling the chat model;
- grounded prompt boundaries and deterministic source attribution;
- the complete ingest → retrieve → grounded generation flow through a fake Ollama server;
- same-conversation recall, cross-conversation isolation, explicit clearing, and window eviction;
- hexagonal dependency rules with ArchUnit;
- Spring AI integration against a test HTTP server that simulates Ollama.

The standard suite does not require a GPU or installed model. Pgvector integration cases run when a
Docker daemon is available and are skipped by Testcontainers when it is not; all other tests remain
offline. The suite validates contract, transport, mapping, schema, persistence, and prompt
composition, but it does not evaluate the quality of a real model's answers.

Conversation tests use the real Spring AI advisor and message-window implementation with the fake
Ollama HTTP server. They assert the messages sent upstream rather than relying on nondeterministic
model wording.

MCP integration tests use the real MCP Java SDK client over Streamable HTTP. They do not call an
LLM: protocol clients invoke tools directly, making discovery, invocation, and error assertions
deterministic. Model tool-selection quality remains an evaluation concern rather than a protocol
unit-test concern.

RAG tests use a small keyword-based `EmbeddingModel` test double. This makes similarity assertions
stable and keeps the normal build offline. The integration test still uses the real Spring AI
`ChatClient`, HTTP serialization, vector store, controller, and generated DTO path; only embeddings
and the external Ollama server are deterministic substitutes. A separate evaluation dataset is
needed to measure real retrieval relevance and answer faithfulness.

The pgvector integration test uses Testcontainers 2 and the same pinned PostgreSQL/pgvector image as
Compose. Its deterministic embedding model emits exactly 768 dimensions and makes no live Ollama
call. The regular Spring integration tests use H2 plus `SimpleVectorStore` only as isolated test
substitutes, so chat tests do not require the production database.

The HTML test report is generated at `build/reports/tests/test/index.html`.
