# OpenAPI and Swagger

The API follows an OpenAPI-first workflow. The source of truth is
`src/main/resources/static/openapi/chat-api.yaml`.

## Build workflow

Before Java compilation, Gradle:

1. validates the OpenAPI document;
2. generates `ChatApi`, `ChatRequest`, `ChatResponse`, and `ApiError`;
3. compiles `ChatController` against the generated interface;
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

`POST /api/v1/chat` accepts:

- required nonblank `message`, at most 16,000 characters;
- optional nullable `context`, at most 8,000 characters.

Responses:

- `200`: generated `answer`;
- `400`: invalid request body;
- `502`: provider failure or invalid provider response.

Prompt Engineering changed the descriptions in the contract but did not change its fields, so Step
1 clients remain compatible.
