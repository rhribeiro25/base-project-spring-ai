# Project architecture

This project supports stateless and conversational chat, controlled tools, grounded questions,
and read-only MCP tools over HTTP. It uses hexagonal architecture: ports separate application logic
from REST, MCP, Ollama, embeddings, and vector storage,
while prompt composition and Spring AI types stay inside outbound infrastructure.

## How a message travels

Solid arrows show the request path. Dashed arrows show interface implementations and configuration. The answer returns through the same path.

```mermaid
flowchart TB
    client["REST client: curl, Postman, or another app"]
    mcpclient["MCP client: Inspector, IDE, or agent host"]

    subgraph api["Spring Boot API · port 8080 by default"]
        direction TB
        subgraph rest["Inbound adapter · infrastructure/adapter/in/rest"]
            controller["Generated ChatApi + ConversationMemoryApi + ToolCallingApi + RagApi + DTOs<br/>Controllers + REST mappers"]
        end
        subgraph mcpin["Inbound adapter · infrastructure/adapter/in/mcp"]
            mcptools["AssistantMcpTools<br/>Schemas, hints, validation, structured results"]
            mcptransport["Spring AI MCP WebMVC server<br/>Streamable HTTP · POST /mcp"]
        end

        subgraph core["Application core · plain Java"]
            usecase["Chat, conversation, tools, ingestion, and grounded-question use cases<br/>Input interfaces"]
            service["Focused application services<br/>Models, knowledge, memory, arithmetic, and dates"]
            port["Model + knowledge-store ports<br/>Output interfaces"]
            domain["Messages, responses, tools, and RAG values<br/>Enforce domain invariants"]
        end

        subgraph outbound["Outbound adapters · infrastructure/adapter/out/ai"]
            prompt["ChatPromptFactory<br/>Render system + user templates with context"]
            adapter["Ollama text + conversational + structured + tool adapters<br/>Convert provider failures to AiProviderException"]
            springai["Spring AI ChatClient<br/>Send Prompt and read answer"]
            tools["ReadOnlyAssistantTools<br/>Arithmetic + current date"]
            rag["RAG prompt + Ollama adapter<br/>Grounded generation"]
            store["PgVectorKnowledgeStoreAdapter<br/>Transactional replace + retrieve"]
            vector["Spring AI PgVectorStore + EmbeddingModel<br/>Durable semantic index"]
            memory["MessageChatMemoryAdvisor + MessageWindowChatMemory<br/>Bounded process-local windows"]
        end

        wiring["BeanConfiguration<br/>Wire text and structured use cases to their ports"]
    end

    ollama["Ollama · port 11434<br/>Run qwen3:4b by default"]
    postgres[("PostgreSQL 18 + pgvector<br/>Flyway schema + vector(768)")]

    client -->|"POST chat, tool, ingestion, or RAG endpoint"| controller
    mcpclient -->|"initialize, tools/list, tools/call"| mcptransport
    mcptransport --> mcptools
    mcptools -->|"calculate or currentDate"| usecase
    controller -->|"ask, askStructured, or clear"| usecase
    service -. implements .-> usecase
    usecase -->|"handled by"| service
    service -->|"generate or generateStructured"| port
    adapter -. implements .-> port
    port -->|"handled by"| adapter
    adapter --> prompt
    prompt -->|"Prompt: system + user"| springai
    springai -->|"HTTP"| ollama
    springai -->|"selected tool call"| tools
    adapter --> memory
    memory -->|"prior messages by conversation ID"| springai
    tools -->|"bounded result"| springai
    service -. "uses domain values" .-> domain
    wiring -. "wires" .-> service
    controller -->|"ingest or ask"| usecase
    service -->|"replace or search knowledge"| port
    port -->|"configured store implementation"| store
    store --> vector
    vector -->|"embedding HTTP"| ollama
    vector -->|"JDBC vector operations"| postgres
    port -->|"configured RAG model implementation"| rag
    rag --> prompt
    rag --> springai

    classDef boundary fill:#e0f2fe,stroke:#0369a1,color:#0c4a6e
    classDef application fill:#dcfce7,stroke:#15803d,color:#14532d
    classDef external fill:#fef3c7,stroke:#b45309,color:#78350f
    class controller,mcptools,mcptransport,prompt,adapter,springai,tools,rag,store,vector,memory boundary
    class usecase,service,port,domain application
    class client,mcpclient,ollama,postgres external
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
`ReadOnlyAssistantTools` adapts the application-owned `AssistantCapabilitiesUseCase` to Spring AI
tool callbacks. The normal and structured operations send no callable tool definitions.

The MCP operation is a second inbound adapter over the same application capability. Spring AI's
WebMVC MCP server handles Streamable HTTP protocol negotiation at `/mcp`, scans
`AssistantMcpTools`, and publishes only `calculate_arithmetic` and `get_current_date`. Tool schemas,
descriptions, structured output schemas, and read-only/idempotent/closed-world hints are part of the
protocol response. MCP calls do not invoke Ollama: the client calls the application use case
directly through the adapter.

The conversation operation follows its own `AskConversationalAiUseCase` and
`ConversationalChatModelPort`. Its adapter registers `MessageChatMemoryAdvisor` on a dedicated
`ChatClient`, passes the validated `ConversationId` on every call, and stores user/assistant turns
in a `MessageWindowChatMemory`. `DELETE` clears only the named window. The existing text,
structured, tool, and RAG clients do not register this advisor, so their behavior stays stateless.

The RAG ingestion operation maps validated text to `KnowledgeDocument`, then
`KnowledgeIngestionService` calls `KnowledgeStorePort.replace`. The pgvector adapter splits the
text, retains source metadata, deletes older chunks for the source, and delegates embeddings and
durable storage to Spring AI's `PgVectorStore` inside one transaction. A
grounded question follows `AskRagService`: it searches the store, skips the chat model when no chunk
qualifies, or calls `RagModelPort` with retrieved `KnowledgeChunk` values. `RagPromptFactory` treats
those chunks as bounded untrusted data. The service derives response sources from chunk metadata,
not model output.

`GlobalExceptionHandler` returns `400` for invalid requests or malformed JSON, and `502` for provider failures or empty model responses.

The REST contract at `src/main/resources/static/openapi/chat-api.yaml` is the source of truth. Gradle
validates it and generates the `ChatApi`, `ConversationMemoryApi`, `ToolCallingApi`, and `RagApi`
interfaces plus HTTP DTOs
under `build/generated/openapi` before Java compilation. Controllers implement those generated
interfaces. Swagger UI serves the same static contract, so runtime documentation and build-time
generation cannot drift.
MCP has its own negotiated JSON-RPC contract and is intentionally not duplicated in OpenAPI.

The core depends on Java and domain types. HTTP and Spring AI live under `infrastructure/adapter`;
`BeanConfiguration` and focused feature configurations form the composition root that scans those
adapters and connects model ports to their use cases. `PocApplication` limits its component scan to
that configuration boundary.
Prompt resources and their paths are external configuration. A different provider can implement
an output port without changing the corresponding service. Conversation memory is bounded and
process-local rather than a durable or auditable history. There is currently no authentication or
document-level authorization, so conversation IDs are not security boundaries. Flyway owns the PostgreSQL vector schema,
and the 768-dimension contract must remain aligned with `nomic-embed-text`.
The MCP endpoint is also unauthenticated in this local learning project, but exposes only bounded
pure functions with no database, filesystem, network, credential, or mutation access.

## How Docker starts the project

```mermaid
flowchart LR
    postgres["postgres<br/>Start pgvector database + healthcheck"]
    ollama["ollama<br/>Start server and pass healthcheck"]
    init["ollama-init<br/>Download chat + embedding models<br/>Exit successfully"]
    app["app<br/>Start API on container port 8080"]
    health["GET /actuator/health<br/>Check application health"]
    volume[("ollama-data<br/>Persist downloaded models")]
    dbvolume[("postgres-data<br/>Persist chunks + embeddings")]

    ollama -->|"healthy"| init
    postgres -->|"healthy"| app
    init -->|"model ready"| app
    ollama -->|"healthy"| app
    app --> health
    app -->|"Chat requests to http://ollama:11434"| ollama
    ollama --- volume
    postgres --- dbvolume
    app -->|"JDBC + Flyway"| postgres
```

The app image is built and tested with JDK 25, then runs on JRE 25. Compose publishes the API,
Ollama, and PostgreSQL only on loopback by default. Application startup runs Flyway before the
pgvector store is used. The health endpoint includes database connectivity; a chat request also
checks model availability.

Implementation: [controller](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/in/rest/ChatController.java),
[text service](../src/main/java/com/rhribeiro/poc/application/service/AskAiService.java),
[structured service](../src/main/java/com/rhribeiro/poc/application/service/AskStructuredAiService.java),
[prompt factory](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/prompt/ChatPromptFactory.java),
[text adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/ollama/OllamaChatModelAdapter.java),
[structured adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/ollama/OllamaStructuredChatModelAdapter.java),
[conversation controller](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/in/rest/ConversationMemoryController.java),
[conversation adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/ollama/OllamaConversationalChatModelAdapter.java),
[tool-calling controller](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/in/rest/ToolCallingController.java),
[tool-calling adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/ollama/OllamaToolCallingChatModelAdapter.java),
[read-only tools](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/tool/ReadOnlyAssistantTools.java),
[assistant capability service](../src/main/java/com/rhribeiro/poc/application/service/AssistantCapabilitiesService.java),
[MCP tools](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/in/mcp/AssistantMcpTools.java),
[RAG controller](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/in/rest/RagController.java),
[RAG service](../src/main/java/com/rhribeiro/poc/application/service/AskRagService.java),
[knowledge store adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/rag/PgVectorKnowledgeStoreAdapter.java),
[vector-store migration](../src/main/resources/db/migration/V1__create_vector_store.sql),
[RAG model adapter](../src/main/java/com/rhribeiro/poc/infrastructure/adapter/out/ai/ollama/OllamaRagModelAdapter.java),
and [Docker Compose](../docker-compose.yml).
