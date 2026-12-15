# Step 3 — Structured Output

## Goal

Provide a predictable, typed response for consumers that need to process model output instead of
displaying free-form text.

## What is new

- additive `POST /api/v1/chat/structured` operation;
- OpenAPI-generated `StructuredChatResponse` HTTP DTO;
- framework-independent `StructuredAiResponse` domain record;
- separate `AskStructuredAiUseCase` and `StructuredChatModelPort` boundaries;
- dedicated `OllamaStructuredChatModelAdapter` and `ChatClient` for the use case;
- Spring AI `.entity(StructuredModelResponse.class)` conversion;
- invariants requiring a nonblank answer and 1–10 nonblank key points;
- safe `502` response when provider output is missing, malformed, or violates the structure;
- domain, service, controller, and fake-Ollama integration tests.

The existing `POST /api/v1/chat` operation remains unchanged for clients that want a normal text
answer.

## Evolution from Step 2

Step 2 controls the instructions and context sent to the model, but its result is still free-form
text. Step 3 adds a second use case for callers that need fields they can validate and process.

| Step 2 — Prompt Engineering | Step 3 — Structured Output |
| --- | --- |
| Controls how the model should answer | Also controls the shape returned to application code |
| Returns one free-form `answer` string | Returns `answer` plus a bounded `keyPoints` collection |
| Uses `ChatClient.call().content()` | Uses `ChatClient.call().entity(...)` |
| Validates that text is nonblank | Validates the typed object and every required field |
| Conversion failures are not applicable | Conversion failures become safe `502` responses |
| Serves clients that display text | Adds an option for clients that process typed data |

Step 3 preserves the Step 2 templates, persona, response style, context boundaries, original
endpoint, and original `ChatResponse`. The structured endpoint is additive rather than a breaking
replacement.

## HTTP contract

Request:

```json
{
  "message": "Explain SOLID principles",
  "context": "Answer for a Java developer"
}
```

Successful response:

```json
{
  "answer": "SOLID is a set of principles for maintainable object-oriented design.",
  "keyPoints": [
    "Single Responsibility keeps each type focused.",
    "Dependency Inversion keeps policy independent of implementation details."
  ]
}
```

## Type boundaries

| Layer | Type | Responsibility |
| --- | --- | --- |
| HTTP adapter | generated `StructuredChatResponse` | Enforce and document the public API shape |
| Application | `AskStructuredAiUseCase` | Expose the structured use case independently of transport |
| Domain | `StructuredAiResponse` | Enforce answer and key-point invariants |
| Outbound adapter | `StructuredModelResponse` | Provide Spring AI with the requested model schema |

Generated HTTP DTOs do not enter the application or domain layers. Spring AI and Jackson types do
not enter the application core.

## Sequence diagram

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as Generated ChatApi / ChatController
    participant Mapper as ChatRestMapper
    participant UseCase as AskStructuredAiUseCase
    participant Port as StructuredChatModelPort
    participant Adapter as OllamaStructuredChatModelAdapter
    participant Prompt as ChatPromptFactory
    participant SpringAI as Spring AI ChatClient
    participant Ollama as Ollama / Qwen

    Client->>API: POST /api/v1/chat/structured<br/>{message, context?}
    API->>API: Validate generated ChatRequest
    alt Invalid request
        API-->>Client: 400 ApiError
    else Valid request
        API->>Mapper: toDomain(ChatRequest)
        Mapper-->>API: Message
        API->>UseCase: askStructured(Message)
        UseCase->>Port: generateStructured(Message)
        Port->>Adapter: Use configured implementation
        Adapter->>Prompt: create(Message)
        Prompt-->>Adapter: System + user Prompt
        Adapter->>SpringAI: call().entity(StructuredModelResponse.class)
        Note over SpringAI: Generate JSON schema and append<br/>format instructions to the prompt
        SpringAI->>Ollama: Prompt with required output schema
        alt Missing, malformed, or invalid output
            Ollama-->>SpringAI: Invalid model text
            SpringAI-->>Adapter: Conversion failure
            Adapter-->>API: AiProviderException
            API-->>Client: 502 ApiError
        else Valid structured output
            Ollama-->>SpringAI: JSON answer + keyPoints
            SpringAI-->>Adapter: StructuredModelResponse
            Adapter->>Adapter: Map and validate StructuredAiResponse
            Adapter-->>UseCase: StructuredAiResponse
            UseCase-->>API: StructuredAiResponse
            API->>Mapper: toResponse(StructuredAiResponse)
            Mapper-->>API: Generated StructuredChatResponse
            API-->>Client: 200 {answer, keyPoints}
        end
    end
```

## Verification

```bash
curl -i http://localhost:8080/api/v1/chat/structured \
  -H 'Content-Type: application/json' \
  -d '{"message":"Explain SOLID principles","context":"Answer for a Java developer"}'
```

Automated verification:

```bash
./gradlew clean build
```

## Reliability boundary

Structured output makes a model response easier to consume, but generation remains probabilistic.
The application treats conversion and invariant failures as provider failures and returns `502`
without exposing internal model output. Downstream business decisions still require deterministic
validation appropriate to their risk.

## Evolution to Step 4

Structured Output gives downstream code a typed result. [Step 4](development-steps.md) will add Tool
Calling so the model can select explicitly exposed, controlled application functions.
