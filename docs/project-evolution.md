# Documentation and project evolution

The project evolves in ordered, independently documented steps. Each completed step builds on the
previous one without moving provider or transport concerns into the application core.

## Completed evolution

| Phase | Result | Detailed document |
| --- | --- | --- |
| Initialization | Reproducible Java, Gradle, and Docker foundation | [Project initialization](initialization.md) |
| Step 1 — Basic Chat | REST API communicates with Qwen through Spring AI and Ollama | [Step 1](step-01-basic-chat.md) |
| OpenAPI-first enhancement | Contract generates the HTTP interface and DTOs | [OpenAPI and Swagger](openapi.md) |
| Step 2 — Prompt Engineering | Structured prompts, configurable persona/style, and delimited context | [Step 2](step-02-prompt-engineering.md) |
| Step 3 — Structured Output | Model output is converted into a validated Java domain object and generated API DTO | [Step 3](step-03-structured-output.md) |
| Step 4 — Tool Calling | Model can select bounded read-only Java functions and use their results | [Step 4](step-04-tool-calling.md) |
| Step 5 — RAG | Questions retrieve semantically relevant chunks before grounded generation | [Step 5](step-05-rag.md) |
| Step 6 — Vector Database | RAG chunks and embeddings persist in PostgreSQL with pgvector | [Step 6](step-06-vector-database.md) |
| Step 7 — Memory | Conversation-scoped chat replays a bounded window of recent turns | [Step 7](step-07-memory.md) |
| Step 8 — MCP | External clients discover and invoke bounded read-only tools over Streamable HTTP | [Step 8](step-08-mcp.md) |

The key behavioral evolution is:

```text
Initialization → Basic chat → Generated API contract → Controlled prompts → Typed output → Tools → RAG → Durable vectors → Memory → MCP
```

Step 1 established reliable question-and-answer transport. Step 2 retained that contract and added
explicit model behavior, instruction priority, configurable persona and style, and separation of
untrusted context from the user question.

Step 3 keeps both earlier endpoints and behaviors intact while adding an operation for callers that
need a predictable response shape instead of free-form text.

Step 4 adds a separate endpoint where the model can request explicitly registered read-only tools.
The framework executes the selected Java method and returns its result to the model before the final
answer is generated.

Step 5 adds document ingestion, chunking, Ollama embeddings, semantic retrieval, grounded prompts,
and deterministic source attribution. Its vector index is deliberately process-local so the RAG
flow can be studied separately from database persistence, which belongs to Step 6.

Step 6 replaces that process-local index with a Flyway-managed PostgreSQL/pgvector store. The RAG
ports and HTTP contract stay stable while source replacement becomes transactional and embeddings
survive application restarts.

Step 7 adds an opt-in conversation endpoint backed by Spring AI's `MessageChatMemoryAdvisor` and a
bounded `MessageWindowChatMemory`. Caller-managed IDs isolate concurrent conversations, and a
delete operation explicitly clears one window. Earlier chat, tool, and RAG operations remain
stateless and backward compatible.

Step 8 extracts deterministic arithmetic and date behavior into an application use case, then
exposes it through both the existing model tool adapter and a new MCP inbound adapter. External MCP
clients negotiate capabilities, discover schemas and safety hints, and call those tools through
Streamable HTTP without involving an LLM.

## Supporting documentation

- [Architecture](architecture.md)
- [Docker setup and runtime](docker.md)
- [Build and testing](testing.md)
- [MCP Inspector](mcp-inspector.md)
- [Cloud environment](cloud-environment.md)
- [Development roadmap](development-steps.md)

## Documentation rule for future steps

Every new step must:

1. receive its own English document;
2. explain the limitation or learning objective inherited from the previous step;
3. include an explicit before/after comparison with the previous step;
4. identify behavior and contracts preserved for backward compatibility;
5. document new domain types, ports, adapters, and important design decisions;
6. include or update flow and sequence diagrams when behavior changes;
7. document automated and manual verification procedures;
8. explain what the next step adds and why it belongs later in the sequence;
9. update the roadmap status and this index;
10. update architecture diagrams when component relationships change;
11. update the OpenAPI contract and Swagger descriptions when the HTTP contract changes.

This structure is intentionally repetitive: each step document must stand on its own as a study
chapter while still showing how the project evolved incrementally.
