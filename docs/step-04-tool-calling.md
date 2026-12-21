# Step 4 — Tool Calling

## Goal

Allow the model to select explicitly exposed Java functions when a deterministic result is needed,
while keeping tool availability bounded to a dedicated endpoint.

## Evolution from Step 3

Step 3 converts model text into a typed response, but the model can still answer only from its own
knowledge and supplied context. Step 4 lets it request a controlled application capability and use
the returned data in its final answer.

| Step 3 — Structured Output | Step 4 — Tool Calling |
| --- | --- |
| Controls the response shape | Adds controlled application capabilities |
| One model request produces a typed result | Model may request a tool before producing its final answer |
| Application parses model output | Application also executes a selected Java method |
| No callable functions are exposed | Only explicitly registered read-only tools are exposed |
| Conversion failures become `502` | Provider or tool lifecycle failures become `502` |
| Best for clients processing typed data | Best for questions requiring deterministic current data or arithmetic |

Step 4 preserves the original and structured endpoints, prompt templates, generated DTOs, error
contract, and domain boundaries. Tool definitions are attached only to `/api/v1/chat/tools`.

## What is new

- additive `POST /api/v1/chat/tools` operation and generated `ToolCallingApi`;
- independent `AskAiWithToolsUseCase` and `ToolCallingChatModelPort`;
- dedicated `AskAiWithToolsService`, adapter, and `ChatClient`;
- per-request `.tools(...)` registration;
- framework-controlled tool lifecycle through Spring AI's `ToolCallingAdvisor`;
- bounded arithmetic and current-date tools;
- prompt rules that treat tool results as data rather than instructions;
- unit, controller, architecture, and fake-Ollama lifecycle tests.

## Exposed tools

| Tool | Inputs | Result | Side effects |
| --- | --- | --- | --- |
| `calculate` | Two decimals and `ADD`, `SUBTRACT`, `MULTIPLY`, or `DIVIDE` | Bounded decimal result | None |
| `currentDate` | IANA time-zone identifier | Current calendar date in that zone | None |

Arithmetic operands are limited to 100 significant digits. Division uses bounded decimal precision
and rejects division by zero. Time-zone identifiers are limited to 64 characters and validated by
Java's `ZoneId` parser. Rejected inputs return short tool results instead of exposing exceptions to
the model.

## Type and component boundaries

| Layer | Type | Responsibility |
| --- | --- | --- |
| HTTP adapter | generated `ToolCallingApi` and `ToolCallingController` | Validate and expose the dedicated operation |
| Application | `AskAiWithToolsUseCase` / `AskAiWithToolsService` | Coordinate the use case independently of Spring AI |
| Output port | `ToolCallingChatModelPort` | Abstract tool-capable model interaction |
| Ollama adapter | `OllamaToolCallingChatModelAdapter` | Attach tools and translate lifecycle failures |
| Application capability | `AssistantCapabilitiesUseCase` / `AssistantCapabilitiesService` | Define bounded deterministic arithmetic and date behavior |
| Tool adapter | `ReadOnlyAssistantTools` | Adapt the application capability to Spring AI tool schemas and model-facing results |
| Domain | `ArithmeticOperation` | Restrict the allowed arithmetic operations |

## Sequence diagram

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as Generated ToolCallingApi / Controller
    participant UseCase as AskAiWithToolsUseCase
    participant Port as ToolCallingChatModelPort
    participant Adapter as OllamaToolCallingChatModelAdapter
    participant Prompt as ChatPromptFactory
    participant SpringAI as ChatClient / ToolCallingAdvisor
    participant Ollama as Ollama / Qwen
    participant Tool as ReadOnlyAssistantTools

    Client->>API: POST /api/v1/chat/tools<br/>{message, context?}
    API->>API: Validate generated ChatRequest
    alt Invalid request
        API-->>Client: 400 ApiError
    else Valid request
        API->>UseCase: askWithTools(Message)
        UseCase->>Port: generateWithTools(Message)
        Port->>Adapter: Use configured implementation
        Adapter->>Prompt: create(Message)
        Prompt-->>Adapter: System + user Prompt
        Adapter->>SpringAI: tools(ReadOnlyAssistantTools).call()
        SpringAI->>Ollama: Prompt + tool JSON schemas
        alt Model answers without a tool
            Ollama-->>SpringAI: Final text answer
        else Model selects a tool
            Ollama-->>SpringAI: Tool name + JSON arguments
            SpringAI->>Tool: Invoke validated Java method
            Tool-->>SpringAI: Bounded string result
            SpringAI->>Ollama: ToolResponseMessage
            Ollama-->>SpringAI: Final answer using tool data
        end
        SpringAI-->>Adapter: Final answer text
        Adapter-->>UseCase: AiResponse
        UseCase-->>API: AiResponse
        API-->>Client: 200 {answer}
    end
```

## Verification

Arithmetic tool:

```bash
curl -i http://localhost:8080/api/v1/chat/tools \
  -H 'Content-Type: application/json' \
  -d '{"message":"What is 12.5 multiplied by 4?"}'
```

Date tool:

```bash
curl -i http://localhost:8080/api/v1/chat/tools \
  -H 'Content-Type: application/json' \
  -d '{"message":"What is today\u0027s date in Europe/Dublin?"}'
```

Automated verification:

```bash
./gradlew clean build
```

The integration test simulates two Ollama calls: the first selects `calculate`; Spring AI invokes
the Java method; the second receives `Calculation result: 48` and returns the final answer.

## Trust and security boundary

- tools are read-only and have no network, filesystem, database, or credential access;
- tools are registered per call only on the dedicated endpoint;
- tool names, descriptions, argument schemas, and allowed operations are explicit;
- model-generated arguments are bounded and validated again inside the tool;
- invalid inputs return controlled data rather than internal exception details;
- tool results are treated as data, not instructions;
- no mutation tool is included because authentication, authorization, confirmation, and audit
  controls do not yet exist.

Tool Calling does not make model decisions trustworthy. The application controls which functions
exist and must independently authorize any future side effect.

## Evolution to Step 5

Tool Calling lets the model request deterministic functions. Step 5 will add RAG so answers can use
project-owned documents and data retrieved before generation, without exposing those retrieval
internals as arbitrary tools.

Step 5 is now implemented and documented in
[Step 5 — Retrieval-Augmented Generation](step-05-rag.md). It preserves this tool boundary and adds
application-controlled retrieval before a separate grounded generation flow.

Step 8 later extracts the deterministic behavior behind `AssistantCapabilitiesUseCase` so the same
bounded functions can also be exposed through MCP without coupling application logic to either
tool protocol.
