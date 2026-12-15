# Docker setup and runtime

## Services

Docker Compose defines three services:

- `ollama`: runs the local model server and stores models in `ollama-data`;
- `ollama-init`: downloads the configured chat and embedding models when necessary and then exits;
- `app`: builds, tests, and runs the Spring Boot API.

The API reaches Ollama through the internal Compose address `http://ollama:11434`. The host ports
are published only on loopback by default:

```text
Client ── localhost:8080 ──> app ── http://ollama:11434 ──> Ollama/Qwen
                                  Docker Compose network
```

## Start everything

```bash
make up
```

Equivalent commands:

```bash
docker compose up -d --wait --wait-timeout 600 ollama
docker compose run --rm ollama-init
docker compose build app
docker compose up -d --no-deps --force-recreate --wait --wait-timeout 600 app
```

Startup order:

1. Ollama starts and passes its healthcheck.
2. `ollama-init` ensures that `OLLAMA_MODEL` and `OLLAMA_EMBEDDING_MODEL` are available.
3. The application image is built and tested.
4. The API starts after model preparation succeeds.
5. The API healthcheck confirms readiness.

## Verify the connection

```bash
docker compose ps -a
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
```

The health endpoint verifies the API. A successful text or structured chat request additionally
verifies the complete application-to-Ollama path. The structured request also verifies model-output
conversion into the typed response. The tool request verifies the two-model-call lifecycle around a
local Java tool execution.
The two RAG requests verify embedding, in-memory indexing, retrieval, and grounded generation.
Ingested data is lost whenever the application container restarts because Step 5 intentionally uses
`SimpleVectorStore` rather than a persistent database.

The latest local verification found `qwen3:4b` loaded, the application health status `UP`, and a
successful model-generated chat response.

## Change the model or host port

```bash
OLLAMA_MODEL=llama3.2:3b OLLAMA_EMBEDDING_MODEL=nomic-embed-text SERVER_PORT=8081 make up
```

The application always listens on port `8080` inside its container. `SERVER_PORT` controls only the
host mapping. The initializer and API share both model variables. `RAG_TOP_K` and
`RAG_SIMILARITY_THRESHOLD` can tune retrieval while keeping defaults of `6` and `0.7`.

## Develop with the API on the host

```bash
docker compose up -d --wait ollama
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

`make down` preserves the downloaded model. `docker compose down -v` also removes the model volume.

The first model download can take several minutes. If it fails, inspect
`docker compose logs ollama ollama-init`, correct network access, and run `make up` again. The first
Step 5 start downloads two models, so it can take longer than earlier steps.
