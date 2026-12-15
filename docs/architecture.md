# Project architecture

This project supports chat, controlled tools, and grounded questions over HTTP. It uses hexagonal
architecture: ports separate application logic from HTTP, Ollama, embeddings, and vector storage,
while prompt composition and Spring AI types stay inside outbound infrastructure.

## How a message travels

Solid arrows show the request path. Dashed arrows show interface implementations and configuration. The answer returns through the same path.

```mermaid
flowchart TB
    client["Client: curl, Postman, or another app"]

    subgraph api["Spring Boot API · port 8080 by default"]
        direction TB
        subgraph rest["Inbound adapter · infrastructure/adapter/in/rest"]
            controller["Generated ChatApi + ToolCallingApi + RagApi + DTOs<br/>Controllers + REST mappers"]
        end

        subgraph core["Application core · plain Java"]
            usecase["Chat, tools, ingestion, and grounded-question use cases<br/>Input interfaces"]
            service["Focused application services<br/>Orchestrate model and knowledge ports"]
            port["Model + knowledge-store ports<br/>Output interfaces"]
            domain["Messages, responses, tools, and RAG values<br/>Enforce domain invariants"]
        end

        subgraph outbound["Outbound adapters · infrastructure/adapter/out/ai"]
            prompt["ChatPromptFactory<br/>Render system + user templates with context"]
            adapter["Ollama text + structured + tool adapters<br/>Convert provider failures to AiProviderException"]
            springai["Spring AI ChatClient<br/>Send Prompt and read answer"]
            tools["ReadOnlyAssistantTools<br/>Arithmetic + current date"]
            rag["RAG prompt + Ollama adapter<br/>Grounded generation"]
            store["InMemoryKnowledgeStoreAdapter<br/>Split, replace, and retrieve chunks"]
            vector["SimpleVectorStore + EmbeddingModel<br/>Process-local semantic index"]
        end

        wiring["BeanConfiguration<br/>Wire text and structured use cases to their ports"]
    end

    ollama["Ollama · port 11434<br/>Run qwen3:4b by default"]

    client -->|"POST chat, tool, ingestion, or RAG endpoint"| controller
    controller -->|"ask or askStructured"| usecase
    service -. implements .-> usecase
    usecase -->|"handled by"| service
    service -->|"generate or generateStructured"| port
    adapter -. implements .-> port
    port -->|"handled by"| adapter
    adapter --> prompt
    prompt -->|"Prompt: system + user"| springai
    springai -->|"HTTP"| ollama
    springai -->|"selected tool call"| tools
    tools -->|"bounded result"| springai
    service -. "uses domain values" .-> domain
    wiring -. "wires" .-> service
    controller -->|"ingest or ask"| usecase
    service -->|"replace or search knowledge"| port
    port -->|"configured store implementation"| store
    store --> vector
    vector -->|"embedding HTTP"| ollama
    port -->|"configured RAG model implementation"| rag
    rag --> prompt
    rag --> springai

    classDef boundary fill:#e0f2fe,stroke:#0369a1,color:#0c4a6e
    classDef application fill:#dcfce7,stroke:#15803d,color:#14532d
    classDef external fill:#fef3c7,stroke:#b45309,color:#78350f
    class controller,prompt,adapter,springai,tools,rag,store,vector boundary
    class usecase,service,port,domain application
    class client,ollama external
```

1. The client sends `{"message":"Explain SOLID principles"}` to `POST /api/v1/chat`.
2. The OpenAPI-generated interface and DTO validation enforce the contract: the message must be nonblank and at most 16,000 characters; optional context is limited to 8,000 characters. `ChatRestMapper` creates a domain `Message`.
3. `AskAiService` receives the message through `AskAiUseCase` and calls `ChatModelPort.generate`.
4. `OllamaChatModelAdapter` implements that port. `ChatPromptFactory` renders resource-backed system and user templates with Spring AI's Prompt API. The system message applies the configured persona, response style, instruction priority, and context-handling rules. The user message places untrusted context and the question inside separate explicit boundaries.
5. The adapter sends the resulting `Prompt` to Ollama and wraps the model output in `AiResponse`. The mapper converts it to `ChatResponse`, and the API returns `200` with `{"answer":"..."}`.

The dedicated `OllamaStructuredChatModelAdapter` follows the same request path, but calls Spring AI's
`.entity(StructuredModelResponse.class)` conversion. The adapter maps that provider-facing type to
`StructuredAiResponse`, whose invariants require a nonblank answer and 1–10 nonblank key points.
The REST mapper then creates the OpenAPI-generated `StructuredChatResponse`. Conversion or invariant
failures are translated to the same safe `502` contract as other provider failures.

The tool-calling operation uses a third dedicated adapter and `ChatClient`. Tools are registered
only for that call. Spring AI's `ToolCallingAdvisor` manages the model → tool → model loop, while
`ReadOnlyAssistantTools` exposes bounded arithmetic and current-date functions. The normal and
structured operations send no callable tool definitions.

The RAG ingestion operation maps validated text to `KnowledgeDocument`, then
`KnowledgeIngestionService` calls `KnowledgeStorePort.replace`. The in-memory adapter splits the
text, retains source metadata, and delegates embeddings and storage to `SimpleVectorStore`. A
grounded question follows `AskRagService`: it searches the store, skips the chat model when no chunk
qualifies, or calls `RagModelPort` with retrieved `KnowledgeChunk` values. `RagPromptFactory` treats
those chunks as bounded untrusted data. The service derives response sources from chunk metadata,
not model output.

`GlobalExceptionHandler` returns `400` for invalid requests or malformed JSON, and `502` for provider failures or empty model responses.

The contract at `src/main/resources/static/openapi/chat-api.yaml` is the source of truth. Gradle
validates it and generates the `ChatApi`, `ToolCallingApi`, and `RagApi` interfaces plus HTTP DTOs
under `build/generated/openapi` before Java compilation. Controllers implement those generated
interfaces. Swagger UI serves the same static contract, so runtime documentation and build-time
generation cannot drift.

The core depends on Java and domain types. HTTP and Spring AI live under `infrastructure/adapter`;
`BeanConfiguration` is the composition root that scans those adapters and connects both model ports
to their use cases. `PocApplication` limits its component scan to that configuration boundary.
Prompt resources and their paths are external configuration. A different provider can implement
an output port without changing the corresponding service. There is currently no durable vector
database, conversation history, or authentication. The Step 5 knowledge index exists only in one
application process and is lost at restart.

## How Docker starts the project

```mermaid
flowchart LR
    ollama["ollama<br/>Start server and pass healthcheck"]
    init["ollama-init<br/>Download chat + embedding models<br/>Exit successfully"]
    app["app<br/>Start API on container port 8080"]
    health["GET /actuator/health<br/>Check application health"]
    volume[("ollama-data<br/>Persist downloaded models")]

    ollama -->|"healthy"| init
    init -->|"model ready"| app
    ollama -->|"healthy"| app
    app --> health
    app -->|"Chat requests to http://ollama:11434"| ollama
    ollama --- volume
```

The app image is built and tested with JDK 25, then runs on JRE 25. Compose publishes the API on `127.0.0.1:8080` by default and Ollama on `127.0.0.1:11434`. The health endpoint checks the application; a chat request also checks model availability.

Implementation: [controller](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/in/rest/ChatController.java),
[text service](../src/main/java/com/rhribeiro/poc/application/service/AskAiService.java),
[structured service](../src/main/java/com/rhribeiro/poc/application/service/AskStructuredAiService.java),
[prompt factory](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/prompt/ChatPromptFactory.java),
[text adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/ollama/OllamaChatModelAdapter.java),
[structured adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/ollama/OllamaStructuredChatModelAdapter.java),
[tool-calling controller](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/in/rest/ToolCallingController.java),
[tool-calling adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/ollama/OllamaToolCallingChatModelAdapter.java),
[read-only tools](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/tool/ReadOnlyAssistantTools.java),
[RAG controller](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/in/rest/RagController.java),
[RAG service](../src/main/java/com/rhribeiro/poc/application/service/AskRagService.java),
[knowledge store adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/rag/InMemoryKnowledgeStoreAdapter.java),
[RAG model adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/ollama/OllamaRagModelAdapter.java),
and [Docker Compose](../docker-compose.yml).
