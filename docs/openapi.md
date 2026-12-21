# OpenAPI and Swagger

The API follows an OpenAPI-first workflow. The source of truth is
`src/main/resources/static/openapi/chat-api.yaml`.

## Build workflow

Before Java compilation, Gradle:

1. validates the OpenAPI document;
2. generates `ChatApi`, `ConversationMemoryApi`, `ToolCallingApi`, `RagApi`, and their DTOs;
3. compiles the controllers against the generated interfaces;
4. makes the same YAML document available to Swagger UI.

Generated sources are written under `build/generated/openapi` and are not committed.

```bash
./gradlew openApiValidate
./gradlew openApiGenerate
```

## Runtime documentation

- Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- Raw contract: [http://localhost:8080/openapi/chat-api.yaml](http://localhost:8080/openapi/chat-api.yaml)

## Current contract

All four chat operations accept the same `ChatRequest`:

- required nonblank `message`, at most 16,000 characters;
- optional nullable `context`, at most 8,000 characters.

Responses:

- `200` from `/api/v1/chat`: generated text `answer`;
- `200` from `/api/v1/chat/structured`: generated `answer` and 1–10 `keyPoints`;
- `200` from `/api/v1/chat/tools`: generated text `answer`, after optional read-only tool calls;
- `200` from `/api/v1/chat/conversations/{conversationId}`: generated text `answer` with recent
  turns from that conversation;
- `400`: invalid request body;
- `502`: provider failure, invalid provider response, or output that cannot be converted to the
  required structure.

RAG operations:

- `POST /api/v1/rag/documents` accepts a safe `source` identifier and 50–100,000 characters of
  plain-text `content`, then returns `201` with the source and generated chunk count;
- `POST /api/v1/rag/ask` accepts a nonblank `question` of at most 16,000 characters, then returns
  `200` with the grounded `answer` and unique retrieved `sources`;
- both operations use the existing generated `ApiError` shape for `400` and `502` responses.

Conversation-memory operations:

- `POST /api/v1/chat/conversations/{conversationId}` reuses `ChatRequest` and `ChatResponse` while
  retaining a bounded recent window under a validated caller-managed identifier;
- `DELETE /api/v1/chat/conversations/{conversationId}` idempotently clears that window and returns
  `204`;
- IDs are 1–100 characters, begin with an alphanumeric character, and contain only alphanumerics,
  `.`, `_`, `:`, or `-`.

Prompt Engineering changed the descriptions in the contract but did not change its fields, so Step
1 clients remain compatible. Step 3 is additive: it introduces `StructuredChatResponse` and a new
operation without changing the existing request or response schemas.

Step 4 adds `ToolCallingApi` and `/api/v1/chat/tools` without changing the existing operations. The
OpenAPI document was version `1.2.0` for that additive contract evolution.

Step 5 adds `RagApi`, `RagDocumentRequest`, `RagIngestionResponse`, `RagQuestionRequest`, and
`RagAnswerResponse` without changing earlier schemas or operations. The OpenAPI document is version
`1.3.0`.

Step 6 changes storage from process-local memory to PostgreSQL/pgvector without changing request or
response fields. The ingestion description now states that source replacement is transactional and
durable. Because the wire contract is unchanged, the API version remains `1.3.0`.

Step 7 adds `ConversationMemoryApi` without changing earlier operations or schemas. This additive
contract evolution changes the OpenAPI version to `1.4.0`.

Step 8 adds the separate `/mcp` Streamable HTTP protocol endpoint. MCP clients negotiate and
discover that contract through MCP initialization and `tools/list`; it is not a REST operation and
is therefore not duplicated in this OpenAPI document. The OpenAPI version remains `1.4.0`.
