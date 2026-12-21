# Step 7 — Conversation Memory

## Goal

Add opt-in multi-turn chat that can use recent user and assistant messages as context. Each
conversation is isolated by a caller-managed identifier, limited to a configurable sliding window,
and can be cleared explicitly. Existing chat, structured output, tool calling, and RAG operations
remain stateless and backward compatible.

## Evolution from Step 6

Step 6 makes project knowledge durable, but every model call is still independent. The model cannot
connect “My name is Renan” with a later “What is my name?” unless both facts are sent again. Step 7
adds conversational context without mixing it with the pgvector knowledge index.

| Step 6 — Stateless calls | Step 7 — Opt-in conversation memory |
| --- | --- |
| Every chat request is independent | Requests with the same conversation ID share recent turns |
| No caller-visible conversation lifecycle | Caller selects an ID and can clear it |
| Previous user and assistant messages are absent | Spring AI adds the bounded window to the prompt |
| All chat endpoints are stateless | Earlier endpoints stay stateless; one new endpoint has memory |
| Restart has no chat state to lose | Process-local windows are cleared by restart |
| pgvector stores external knowledge | Chat memory stores recent dialogue context |

The OpenAPI change is additive. `ChatRequest`, `ChatResponse`, and every Step 1–6 path retain their
fields and behavior.

## HTTP contract

Continue a conversation:

```http
POST /api/v1/chat/conversations/{conversationId}
Content-Type: application/json

{"message":"My preferred language is Java."}
```

Clear it idempotently:

```http
DELETE /api/v1/chat/conversations/{conversationId}
```

Conversation IDs are 1–100 characters, start with an alphanumeric character, and contain only
letters, digits, `.`, `_`, `:`, or `-`. The ID is a routing key, not an authenticated user identity.
Until authentication and authorization exist, clients must not place secrets in memory or treat an
unpredictable ID as access control.

## Domain, ports, and adapters

- `ConversationId` is a framework-independent value object that normalizes and validates IDs;
- `AskConversationalAiUseCase` exposes `ask` and `clear` to inbound adapters;
- `AskConversationalAiService` validates dependencies and delegates through the output port;
- `ConversationalChatModelPort` keeps Spring AI outside the application core;
- `ConversationMemoryController` implements the generated `ConversationMemoryApi`;
- `OllamaConversationalChatModelAdapter` owns the memory-aware Spring AI client;
- `MemoryConfiguration` creates the bounded `MessageWindowChatMemory` and wires the use case.

The adapter registers `MessageChatMemoryAdvisor` only on its dedicated `ChatClient`. Each call
supplies `ChatMemory.CONVERSATION_ID`; Spring AI loads prior messages before the model call and adds
the new user and assistant messages afterward. The existing model adapters never receive the
advisor, which prevents accidental behavior changes to established endpoints.

## Memory window

`MessageWindowChatMemory` evicts old messages when a conversation exceeds
`CHAT_MEMORY_MAX_MESSAGES`. The default is 20 and accepted values range from 2 through 100. Spring
AI evicts complete turns, so an assistant answer is not retained without its associated user
message. A bounded window controls prompt growth, latency, and model context usage.

This is chat memory, not complete chat history:

- it keeps only messages useful to upcoming model calls;
- it is stored in the application's process memory;
- restart, replacement, or scaling to another replica loses or separates windows;
- it has no audit, retention, search, ownership, or compliance semantics.

A future durable history feature should use an authenticated conversation model and a repository
designed for records and retention. It should not infer audit history from the advisor window.

## Request sequence

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as ConversationMemoryApi / Controller
    participant UseCase as AskConversationalAiService
    participant Adapter as OllamaConversationalChatModelAdapter
    participant Advisor as MessageChatMemoryAdvisor
    participant Memory as MessageWindowChatMemory
    participant Model as Ollama / Qwen

    Client->>API: POST /conversations/session-42 {message}
    API->>API: Validate ConversationId + ChatRequest
    API->>UseCase: ask(conversationId, message)
    UseCase->>Adapter: generate(conversationId, message)
    Adapter->>Advisor: Prompt + conversation ID
    Advisor->>Memory: get(session-42)
    Memory-->>Advisor: bounded prior messages
    Advisor->>Memory: add current user message
    Advisor->>Model: system + prior turns + current prompt
    Model-->>Advisor: assistant answer
    Advisor->>Memory: add assistant message
    Advisor-->>Adapter: answer
    Adapter-->>API: AiResponse
    API-->>Client: 200 {answer}
```

## Isolation and clearing

```mermaid
sequenceDiagram
    actor Client
    participant API
    participant Memory

    Client->>API: POST conversation A: "My name is Renan"
    API->>Memory: add(A, user + assistant)
    Client->>API: POST conversation B: "What is my name?"
    Memory-->>API: get(B) = empty
    Client->>API: DELETE conversation A
    API->>Memory: clear(A)
    Client->>API: POST conversation A: "What is my name?"
    Memory-->>API: get(A) = empty
```

Clearing an unknown conversation also returns `204`, making cleanup safe to retry. Clearing one ID
does not affect another ID.

## Configuration

| Variable | Default | Purpose |
| --- | --- | --- |
| `CHAT_MEMORY_MAX_MESSAGES` | `20` | Maximum recent messages supplied to the model per conversation |

The configuration rejects values below 2 because one complete turn requires a user and assistant
message. It caps the value at 100 to prevent accidental unbounded prompt growth.

## Verification

Complete build:

```bash
./gradlew clean build
```

Focused automated tests:

```bash
./gradlew test --tests '*Conversation*' --tests '*MemoryConfigurationTest'
```

Manual flow:

```bash
curl -s http://localhost:8080/api/v1/chat/conversations/manual-demo \
  -H 'Content-Type: application/json' \
  -d '{"message":"My name is Renan."}'

curl -s http://localhost:8080/api/v1/chat/conversations/manual-demo \
  -H 'Content-Type: application/json' \
  -d '{"message":"What is my name?"}'

curl -i -X DELETE http://localhost:8080/api/v1/chat/conversations/manual-demo

curl -s http://localhost:8080/api/v1/chat/conversations/manual-demo \
  -H 'Content-Type: application/json' \
  -d '{"message":"What is my name?"}'
```

The automated integration test uses the real Spring AI advisor and `ChatClient` with a fake Ollama
HTTP server. It verifies that a second request contains the first turn, another conversation does
not receive it, and clearing removes it. Unit tests cover the domain ID contract, application port
delegation, REST validation, safe errors, and complete-turn window eviction.

## Limitations

- memory is local to one application instance and disappears on restart;
- concurrent calls using the same ID are not serialized into a guaranteed turn order;
- conversation IDs are caller-controlled and have no owner until authentication is added;
- the window is message-count based rather than token-count based;
- tool and RAG operations do not yet participate in conversational memory;
- retained prompts may contain personal data, so production use needs retention and privacy rules.

## Evolution to Step 8

Step 8 adds MCP so the application can discover and call external tools and data sources through a
standard protocol. Memory belongs first because later MCP interactions need an explicit
conversation scope, but MCP remains a separate integration boundary: remembering a turn must not
implicitly authorize an external action.

Step 8 is now implemented as a read-only Streamable HTTP MCP server and documented in
[Step 8 — Model Context Protocol](step-08-mcp.md). It exposes controlled capabilities to external
MCP clients without granting remembered conversations any additional authority.
