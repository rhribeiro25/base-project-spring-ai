# Step 1 — Basic Chat

## Goal

Accept a question over HTTP, send it to a local language model, and return the generated answer as
JSON.

## Evolution from project initialization

Initialization created a reproducible Java, Gradle, and Docker environment, but it did not yet
provide the complete provider-independent chat flow. Step 1 turns that technical foundation into
the first usable AI capability.

| Initialization | Step 1 — Basic Chat |
| --- | --- |
| Provides the application and container foundation | Provides a usable question-and-answer capability |
| Starts Spring Boot and Ollama | Connects them through Spring AI |
| Focuses on repeatable startup | Adds domain values, use cases, ports, and adapters |
| Verifies service health | Verifies chat behavior, errors, and architecture boundaries |

The Docker startup model and Gradle build remain unchanged; Step 1 builds application behavior on
top of them.

## Delivered behavior

- `POST /api/v1/chat` endpoint;
- Spring AI integration with Ollama and the default `qwen3:4b` model;
- hexagonal separation between domain, application, inbound adapters, and outbound adapters;
- framework-independent `AskAiUseCase` and `ChatModelPort` interfaces;
- request validation and controlled `400` and `502` error responses;
- unit, integration, and ArchUnit tests;
- complete execution through Docker Compose.

## Basic flow

```text
Client → REST API → AskAiUseCase → ChatModelPort → Spring AI → Ollama/Qwen
```

The domain contains `Message` and `AiResponse` values. `AskAiService` implements the use case and
delegates model generation through `ChatModelPort`. `OllamaChatModelAdapter` is the current outbound
implementation, so the application core does not depend on Ollama.

## Sequence diagram

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as Chat API / Controller
    participant Mapper as ChatRestMapper
    participant UseCase as AskAiUseCase
    participant Service as AskAiService
    participant Port as ChatModelPort
    participant Adapter as OllamaChatModelAdapter
    participant SpringAI as Spring AI ChatClient
    participant Ollama as Ollama / Qwen

    Client->>API: POST /api/v1/chat {message}
    API->>API: Validate request
    alt Invalid request
        API-->>Client: 400 ApiError
    else Valid request
        API->>Mapper: Convert request to Message
        Mapper-->>API: Message
        API->>UseCase: ask(Message)
        UseCase->>Service: Execute use case
        Service->>Port: generate(Message)
        Port->>Adapter: Use configured implementation
        Adapter->>SpringAI: Send question
        SpringAI->>Ollama: Generate completion
        alt Provider failure or empty response
            Ollama-->>Adapter: Error or invalid response
            Adapter-->>API: AiProviderException
            API-->>Client: 502 ApiError
        else Successful response
            Ollama-->>SpringAI: Model output
            SpringAI-->>Adapter: Answer text
            Adapter-->>Service: AiResponse
            Service-->>API: AiResponse
            API->>Mapper: Convert to ChatResponse
            Mapper-->>API: ChatResponse
            API-->>Client: 200 {answer}
        end
    end
```

## OpenAPI-first enhancement

The HTTP API was later made contract-first. The YAML contract became the source of truth, and the
build began generating the API interface and DTOs instead of maintaining transport models manually.
See [OpenAPI and Swagger](openapi.md).

## Verification

```bash
curl -i http://localhost:8080/api/v1/chat \
  -H 'Content-Type: application/json' \
  -d '{"message":"Explain SOLID principles"}'
```

A successful request returns `200` and a JSON object containing a nonblank `answer`.

## Evolution to Step 2

Basic Chat provided reliable transport and provider integration. It did not yet fully define the
assistant persona, response style, instruction priority, or the trust boundary between question and
reference context. [Step 2](step-02-prompt-engineering.md) adds those controls without changing the
endpoint shape.
