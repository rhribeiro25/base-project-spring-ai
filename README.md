# base-project-spring-ai

A REST chat API built with Java 25, Spring Boot, Spring AI, Ollama, and Qwen. Clients submit a
question with optional reference context. The application validates the request, builds separate
system and user messages, calls the local model, and returns either a text answer or a typed answer
with key points. A dedicated endpoint can let the model invoke explicitly exposed read-only tools.
The RAG endpoints can ingest project knowledge and answer questions from semantically retrieved
chunks while returning the sources used.
Conversation-scoped chat retains a bounded window of recent turns for contextual follow-up
questions while keeping the original chat operation stateless.
The application also exposes bounded read-only capabilities to external MCP clients over
Streamable HTTP.

The project uses hexagonal architecture and an OpenAPI-first HTTP contract. Gradle validates the
contract and generates the API interface and DTOs before compiling the application.

## Quick start

Prerequisites: Docker, Docker Compose, Make, and Internet access on the first run.

```bash
make up
```

Available endpoints:

- API: [http://localhost:8080](http://localhost:8080)
- Swagger UI: [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- OpenAPI contract: [http://localhost:8080/openapi/chat-api.yaml](http://localhost:8080/openapi/chat-api.yaml)
- Health check: [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)

Test the chat API:

```bash
curl -i http://localhost:8080/api/v1/chat \
  -H 'Content-Type: application/json' \
  -d '{"message":"Explain SOLID principles"}'
```

Request a typed answer:

```bash
curl -i http://localhost:8080/api/v1/chat/structured \
  -H 'Content-Type: application/json' \
  -d '{"message":"Explain SOLID principles"}'
```

Allow the model to use read-only tools:

```bash
curl -i http://localhost:8080/api/v1/chat/tools \
  -H 'Content-Type: application/json' \
  -d '{"message":"What is 12.5 multiplied by 4?"}'
```

Ingest knowledge and ask a grounded question:

```bash
curl -i http://localhost:8080/api/v1/rag/documents \
  -H 'Content-Type: application/json' \
  -d '{"source":"refund-policy","content":"Refund requests are accepted within 30 days when the original receipt is available."}'

curl -i http://localhost:8080/api/v1/rag/ask \
  -H 'Content-Type: application/json' \
  -d '{"question":"How long do I have to request a refund?"}'
```

Continue and clear a conversation:

```bash
curl -i http://localhost:8080/api/v1/chat/conversations/demo-session \
  -H 'Content-Type: application/json' \
  -d '{"message":"My preferred language is Java."}'

curl -i http://localhost:8080/api/v1/chat/conversations/demo-session \
  -H 'Content-Type: application/json' \
  -d '{"message":"Which language do I prefer?"}'

curl -i -X DELETE http://localhost:8080/api/v1/chat/conversations/demo-session
```

Inspect the MCP server interactively (requires a supported Node.js 22/24/26 release):

```bash
make inspector
```

Run repeatable Inspector CLI checks with the same checked-in connection configuration:

```bash
make inspector-tools
make inspector-calculator
make inspector-date
```

See [MCP Inspector](docs/mcp-inspector.md) for UI usage, configuration overrides, security notes,
and troubleshooting.

Stop the services while preserving the downloaded model:

```bash
make down
```

## Documentation

- [Documentation index and project evolution](docs/project-evolution.md)
- [Project initialization](docs/initialization.md)
- [Step 1 — Basic Chat](docs/step-01-basic-chat.md)
- [Step 2 — Prompt Engineering](docs/step-02-prompt-engineering.md)
- [Step 3 — Structured Output](docs/step-03-structured-output.md)
- [Step 4 — Tool Calling](docs/step-04-tool-calling.md)
- [Step 5 — Retrieval-Augmented Generation](docs/step-05-rag.md)
- [Step 6 — PostgreSQL Vector Database](docs/step-06-vector-database.md)
- [Step 7 — Conversation Memory](docs/step-07-memory.md)
- [Step 8 — Model Context Protocol](docs/step-08-mcp.md)
- [MCP Inspector](docs/mcp-inspector.md)
- [Architecture](docs/architecture.md)
- [Docker setup and runtime](docs/docker.md)
- [OpenAPI and Swagger](docs/openapi.md)
- [Build and testing](docs/testing.md)
- [Cloud environment](docs/cloud-environment.md)
- [Development roadmap](docs/development-steps.md)

## Technology stack

| Component | Version |
| --- | --- |
| Java | 25 |
| Spring Boot | 4.1.1 |
| Spring AI | 2.0.1 |
| MCP Java SDK | 2.0.0 (managed by the Spring AI BOM) |
| MCP Inspector | 2.20.0 |
| PostgreSQL / pgvector | 18 / 1.0.0 |
| Flyway | 12.4.0 |
| Testcontainers | 2.0.5 |
| Gradle Wrapper | 9.8.0 |
| OpenAPI Generator | 7.28.0 |
| Springdoc / Swagger UI | 3.1.1 |
| Lombok | 1.18.48 |
| ArchUnit | 1.5.1 |

## Configuration

| Variable | Default when running on the host | Purpose |
| --- | --- | --- |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | Ollama server address |
| `OLLAMA_MODEL` | `qwen3:4b` | Model used by the API and Docker initializer |
| `OLLAMA_EMBEDDING_MODEL` | `nomic-embed-text` | Model used to embed documents and questions |
| `SERVER_PORT` | `8080` | Application HTTP port |
| `AI_ASSISTANT_NAME` | `Base Project Assistant` | Persona used in the system prompt |
| `AI_RESPONSE_STYLE` | `concise, practical, and explicit about uncertainty` | Required answer style |
| `RAG_TOP_K` | `6` | Maximum chunks retrieved for a grounded question |
| `RAG_SIMILARITY_THRESHOLD` | `0.7` | Minimum vector similarity accepted for retrieval |
| `DB_URL` | `jdbc:postgresql://localhost:5432/ragdb` | PostgreSQL JDBC URL |
| `DB_USERNAME` | `rag` | PostgreSQL application user |
| `DB_PASSWORD` | `rag` | Local-development PostgreSQL password |
| `CHAT_MEMORY_MAX_MESSAGES` | `20` | Maximum recent messages retained per conversation |
| `MCP_SERVER_NAME` | `base-project-spring-ai` | Name advertised during MCP initialization |
| `MCP_SERVER_VERSION` | `0.1.0` | Server implementation version advertised to MCP clients |
| `MCP_ALLOWED_ORIGINS` | `http://localhost:6274,http://127.0.0.1:6274` | Browser origins accepted by the MCP transport security boundary |
| `MCP_ALLOWED_HOSTS` | `localhost:*,127.0.0.1:*,app:*` | HTTP Host values accepted by the MCP transport security boundary |

## Build

Use JDK 25 for host development:

```bash
./gradlew clean build
```

The build validates and generates the OpenAPI contract, compiles the code, runs all tests, checks
the architectural rules, and creates the executable JAR.

## Current scope

Basic Chat, Prompt Engineering, Structured Output, read-only Tool Calling, RAG, durable pgvector
storage, bounded Conversation Memory, and a read-only MCP server are complete. Multi-provider
support is the next roadmap step. The application currently has no authentication, durable chat
history, document-level authorization,
external side-effecting tools, or privileged LLM-controlled actions.
