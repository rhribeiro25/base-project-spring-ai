# Step 8 — Model Context Protocol

## Goal

Expose a small set of application capabilities through the Model Context Protocol (MCP), so an
external agent host, IDE, or MCP Inspector can discover their schemas and invoke them without a
custom REST integration. The server uses Streamable HTTP at `/mcp` and publishes only two bounded,
read-only tools.

## Evolution from Step 7

Step 7 remembers recent dialogue inside one application process, but capabilities remain coupled to
the application's own ChatClient flow. Step 8 creates a standard protocol boundary that external
MCP clients can negotiate and inspect.

| Step 7 — Conversation memory | Step 8 — MCP server |
| --- | --- |
| HTTP clients know application-specific REST paths | MCP clients negotiate a standard protocol |
| Tool schemas are sent only to the configured Ollama model | External clients discover schemas with `tools/list` |
| Java tool callbacks belong to one model call | MCP tools are callable independently of an LLM |
| Tool results are strings optimized for the model loop | MCP tools return compact structured objects |
| No tool safety metadata crosses the process boundary | Read-only, idempotent, destructive, and open-world hints are advertised |
| Conversation ID scopes remembered text | MCP session scopes protocol exchange, not authorization |

All Step 1–7 REST paths, request/response schemas, prompts, memory behavior, RAG persistence, and
provider configuration remain compatible. MCP is a separate negotiated protocol, so the OpenAPI
document remains version `1.4.0`.

## Transport and dependencies

The application already uses Spring MVC, so it adds
`spring-ai-starter-mcp-server-webmvc` at the existing Spring AI `2.0.1` BOM version. That starter
brings the compatible MCP Java SDK `2.0.0` transitively; the project does not override the SDK.

The server explicitly selects `STREAMABLE` rather than the deprecated SSE transport. The endpoint
is `/mcp` on the same host and port as the REST API, so Docker Compose needs no additional service,
network, or volume.

## Exposed tools

| Tool | Inputs | Structured result | Hints |
| --- | --- | --- | --- |
| `calculate_arithmetic` | `left`, `operation`, `right` | `{ "value": "50" }` | read-only, idempotent, non-destructive, closed-world |
| `get_current_date` | IANA `zoneId` | `{ "zoneId": "Europe/Dublin", "date": "2026-12-21" }` | read-only, idempotent, non-destructive, closed-world |

Names are verb-first and descriptions state what the tool does, when it applies, and its limits.
Every parameter has a description and example. Output schemas are generated, so clients receive
both input and output contracts during discovery.

`calculate_arithmetic` supports `ADD`, `SUBTRACT`, `MULTIPLY`, and `DIVIDE`. Each decimal operand is
limited to 100 significant digits and division by zero is refused. `get_current_date` accepts an
IANA time-zone identifier of at most 64 characters. It does not provide time, forecasts, or date
arithmetic.

## Shared application capability

Step 4 originally placed arithmetic and date logic directly in `ReadOnlyAssistantTools`. Step 8
extracts that behavior into plain Java application code:

| Layer | Type | Responsibility |
| --- | --- | --- |
| Input port | `AssistantCapabilitiesUseCase` | Provider- and protocol-independent arithmetic/date contract |
| Application service | `AssistantCapabilitiesService` | Bounds, semantic validation, clock use, deterministic calculation |
| Existing AI adapter | `ReadOnlyAssistantTools` | Convert use-case results to Step 4 model-facing strings |
| MCP inbound adapter | `AssistantMcpTools` | Publish MCP names, descriptions, schemas, hints, and structured results |
| MCP transport | Spring AI WebMVC MCP server | Initialize sessions and handle `tools/list` / `tools/call` over `/mcp` |

The domain and application layers import no MCP or Spring types. The MCP adapter depends inward on
the input port, and the same use case remains testable without HTTP, MCP, Spring, or Ollama.

## Discovery and call flow

```mermaid
sequenceDiagram
    autonumber
    actor Client as MCP Client
    participant Transport as Spring AI MCP WebMVC
    participant Adapter as AssistantMcpTools
    participant UseCase as AssistantCapabilitiesUseCase

    Client->>Transport: initialize
    Transport-->>Client: protocol version + server info + tool capability
    Client->>Transport: notifications/initialized
    Client->>Transport: tools/list
    Transport-->>Client: names + descriptions + schemas + hints
    Client->>Transport: tools/call calculate_arithmetic(args)
    Transport->>Transport: Validate JSON arguments against input schema
    Transport->>Adapter: calculateArithmetic(left, operation, right)
    Adapter->>UseCase: calculate(...)
    UseCase-->>Adapter: BigDecimal result
    Adapter-->>Transport: CalculationResult
    Transport-->>Client: isError=false + structuredContent
```

## Refusal flow

```mermaid
sequenceDiagram
    autonumber
    actor Client as MCP Client
    participant Server as MCP Server
    participant Tool as AssistantMcpTools
    participant UseCase as AssistantCapabilitiesService

    Client->>Server: tools/call DIVIDE with right=0
    Server->>Tool: structurally valid arguments
    Tool->>UseCase: calculate(1, DIVIDE, 0)
    UseCase-->>Tool: IllegalArgumentException with actionable safe message
    Tool-->>Server: exception
    Server-->>Client: isError=true + "right must not be zero..."
    Client->>Server: tools/call ADD with valid arguments
    Server-->>Client: isError=false + {value: "3"}
```

Semantic failures throw model-readable `IllegalArgumentException` messages. Spring AI converts
them to MCP tool results with `isError=true`; the session remains usable. Messages never include
stack traces, SQL, file paths, credentials, or rejected caller values.

## Configuration

```yaml
spring:
  ai:
    mcp:
      server:
        name: ${MCP_SERVER_NAME:base-project-spring-ai}
        version: ${MCP_SERVER_VERSION:0.1.0}
        protocol: STREAMABLE
        type: SYNC
        streamable-http:
          mcp-endpoint: /mcp
```

The server advertises tool capability only. Resource, prompt, and completion capabilities are
disabled; downstream MCP client tools are not re-exposed; and change notifications are disabled
because the tool set is static.

## Security boundary

The project still has no authentication. Consequently `/mcp` is suitable only for the local study
environment described by this repository. It must not be exposed publicly in this form.

Risk is intentionally limited:

- exactly two tools are exposed; the Step 4 callback names do not leak into MCP;
- both tools are pure, bounded, and closed-world;
- tools have no database, filesystem, network, credential, conversation, or mutation access;
- model-generated arguments are schema-validated and semantically validated server-side;
- invalid values produce short corrective errors without echoing untrusted content;
- no CRUD, deletion, write, or arbitrary query tool exists.

A production MCP endpoint needs the application's future Spring Security OAuth resource-server
boundary, per-user authorization, audit logging, rate limits, and deployment-specific exposure
controls. Safety hints inform clients; they are not authorization.

## Verification

Complete build:

```bash
./gradlew clean build
```

Focused deterministic suite:

```bash
./gradlew test --tests '*Mcp*' --tests '*AssistantCapabilities*'
```

The integration test starts the real WebMVC transport on a random port and connects with the real
MCP Java SDK client. It verifies:

1. protocol initialization and server identity;
2. exact discovery of two tools and no accidental callback exposure;
3. nonblank descriptions, input/output schemas, and all four safety hints;
4. a successful Streamable HTTP call with structured output;
5. structural JSON-schema refusal for a missing required argument;
6. a semantic refusal with `isError=true`;
7. a successful call on the same session after that refusal.

No live model or API key is involved.

For a running local stack, the repository provides a pinned Inspector, shared connection
configuration, interactive web UI, and CLI smoke checks:

```bash
make inspector
make inspector-tools
make inspector-calculator
make inspector-date
```

The targets use [`mcp-inspector.json`](../mcp-inspector.json) as a read-only session configuration
and pin `@modelcontextprotocol/inspector` `2.20.0`. See the dedicated
[MCP Inspector guide](mcp-inspector.md) for prerequisites, UI workflow, overrides, security notes,
and troubleshooting.

## Limitations

- the MCP HTTP endpoint is unauthenticated;
- the server offers tools only, not MCP resources, prompts, completions, sampling, or elicitation;
- the application does not yet act as an outbound MCP client to third-party servers;
- tool selection by a real LLM is probabilistic and needs a separate evaluation dataset;
- synchronous tools are appropriate for these fast pure functions, not slow external integrations;
- safety hints can guide clients but cannot enforce their behavior.

## Evolution to Step 9

Step 9 adds multiple model providers. MCP belongs before that step because the tool protocol and
application capability must remain provider-independent: Ollama, OpenAI, or Anthropic should be
able to consume the same external tool contract without changing the domain or MCP server.
