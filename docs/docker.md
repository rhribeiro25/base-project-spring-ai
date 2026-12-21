# Docker setup and runtime

## Services

Docker Compose defines four services:

- `postgres`: runs PostgreSQL 18 with pgvector and stores data in `postgres-data`;
- `ollama`: runs the local model server and stores models in `ollama-data`;
- `ollama-init`: downloads the configured chat and embedding models when necessary and then exits;
- `app`: builds, tests, and runs the Spring Boot API.

The API reaches Ollama at `http://ollama:11434` and PostgreSQL at `postgres:5432` on the internal
Compose network. Host ports are published only on loopback by default:

```text
Client ── localhost:8080 ──> app ── http://ollama:11434 ──> Ollama/Qwen
                               └── jdbc:postgresql://postgres:5432 ──> PostgreSQL/pgvector
```

## Start everything

```bash
make up
```

Equivalent commands:

```bash
docker compose up -d --wait --wait-timeout 600 postgres ollama
docker compose run --rm ollama-init
docker compose build app
docker compose up -d --no-deps --force-recreate --wait --wait-timeout 600 app
```

Startup order:

1. PostgreSQL and Ollama start and pass their healthchecks.
2. `ollama-init` ensures that `OLLAMA_MODEL` and `OLLAMA_EMBEDDING_MODEL` are available.
3. The application image is built and tested.
4. The API starts after the database and model preparation succeed.
5. Flyway creates the pgvector table and indexes when the database is new.
6. The API healthcheck confirms application and database readiness.

## Verify the connection

```bash
docker compose ps -a
docker compose exec postgres pg_isready -U rag -d ragdb
curl -f http://localhost:11434/api/tags
curl -f http://localhost:8080/actuator/health
curl -i http://localhost:8080/api/v1/chat \
  -H 'Content-Type: application/json' \
  -d '{"message":"Reply with a short greeting."}'
curl -i http://localhost:8080/api/v1/chat/structured \
  -H 'Content-Type: application/json' \
  -d '{"message":"Explain SOLID in two key points."}'
curl -i http://localhost:8080/api/v1/chat/tools \
  -H 'Content-Type: application/json' \
  -d '{"message":"What is 12.5 multiplied by 4?"}'
curl -i http://localhost:8080/api/v1/rag/documents \
  -H 'Content-Type: application/json' \
  -d '{"source":"refund-policy","content":"Refund requests are accepted within 30 days when the original receipt is available."}'
curl -i http://localhost:8080/api/v1/rag/ask \
  -H 'Content-Type: application/json' \
  -d '{"question":"How long do I have to request a refund?"}'
curl -i http://localhost:8080/api/v1/chat/conversations/docker-demo \
  -H 'Content-Type: application/json' \
  -d '{"message":"Remember that my preferred language is Java."}'
curl -i http://localhost:8080/api/v1/chat/conversations/docker-demo \
  -H 'Content-Type: application/json' \
  -d '{"message":"What is my preferred language?"}'
```

The health endpoint verifies the API. A successful text or structured chat request additionally
verifies the complete application-to-Ollama path. The structured request also verifies model-output
conversion into the typed response. The tool request verifies the two-model-call lifecycle around a
local Java tool execution.
The two RAG requests verify embedding, pgvector persistence, retrieval, and grounded generation.
Restarting only `app` preserves indexed data in PostgreSQL.
Conversation memory is process-local, so restarting `app` clears conversation windows.
The same `app` process serves Streamable HTTP MCP at `/mcp`; no additional Compose service or port
is required.

The latest local verification found `qwen3:4b` loaded, the application health status `UP`, and a
successful model-generated chat response.

## Change the model or host port

```bash
OLLAMA_MODEL=llama3.2:3b OLLAMA_EMBEDDING_MODEL=nomic-embed-text SERVER_PORT=8081 make up
```

The application always listens on port `8080` inside its container. `SERVER_PORT` controls only the
host mapping. The initializer and API share both model variables. `RAG_TOP_K` and
`RAG_SIMILARITY_THRESHOLD` can tune retrieval while keeping defaults of `6` and `0.7`.
`POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, and `POSTGRES_PORT` configure the local database.
`CHAT_MEMORY_MAX_MESSAGES` configures a per-conversation window from 2 through 100 messages.
`MCP_SERVER_NAME` and `MCP_SERVER_VERSION` control the implementation identity advertised to MCP
clients.

After startup, verify MCP from a host with Node.js 22.19 or later:

```bash
npx --yes @modelcontextprotocol/inspector@2.8.0 --cli \
  --transport http --server-url http://localhost:8080/mcp \
  --method tools/list --format json
```

## Develop with the API on the host

```bash
docker compose up -d --wait postgres ollama
docker compose run --rm ollama-init
./gradlew bootRun
```

Stop the Compose `app` service first if it already occupies port `8080`.

## Operations

```bash
make ps
make logs
make down
```

`make down` preserves downloaded models and indexed knowledge. `docker compose down -v` removes both
named volumes and permanently deletes local database data.

The first model download can take several minutes. If it fails, inspect
`docker compose logs ollama ollama-init`, correct network access, and run `make up` again. The first
Step 5 and later download two models, so the first start can take longer than earlier steps. For
database startup or migration failures, inspect `docker compose logs postgres app`.
