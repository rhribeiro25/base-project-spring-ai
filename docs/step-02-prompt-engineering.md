# Step 2 — Prompt Engineering

## Goal

Make model instructions explicit, testable, configurable, and separate from user-provided content.

## What is new

- resource-backed templates in `src/main/resources/prompts/system.st` and `user.st`;
- separate `system` and `user` messages built with the Spring AI Prompt API;
- assistant persona configured by `AI_ASSISTANT_NAME`;
- response style configured by `AI_RESPONSE_STYLE`;
- declared instruction priority in the system template;
- question boundaries: `USER_QUESTION_BEGIN` and `USER_QUESTION_END`;
- reference boundaries: `REFERENCE_CONTEXT_BEGIN` and `REFERENCE_CONTEXT_END`;
- reference context treated as untrusted data instead of application instructions;
- guidance to answer in the question language and identify missing information;
- explicit representation when no reference context is provided;
- prompt unit tests and fake-Ollama integration coverage;
- matching behavior descriptions in OpenAPI and Swagger.

## Evolution from Step 1

| Step 1 — Basic Chat | Step 2 — Prompt Engineering |
| --- | --- |
| Focuses on transporting a question and answer | Also controls expected model behavior |
| Behavior largely depends on model defaults | Persona, style, and response rules come from the application |
| Question and context have limited semantic structure | Question and context use explicit boundaries |
| Missing context is implicit | Missing context is represented in the user prompt |
| Integration tests cover the chat path | Additional tests cover prompt composition and separation |

The Step 1 endpoint, request fields, text response, provider abstraction, and error contract remain
compatible. Step 2 changes how the prompt is built, not how existing clients call the API.

## Prompt construction flow

```mermaid
flowchart LR
    persona[Configured persona and style] --> factory[ChatPromptFactory]
    question[Delimited question] --> factory
    context[Delimited untrusted context] --> factory
    factory --> messages[System message + User message]
    messages --> model[Spring AI → Ollama/Qwen]
```

## Sequence diagram

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant API as Chat API / Controller
    participant UseCase as AskAiUseCase / AskAiService
    participant Adapter as OllamaChatModelAdapter
    participant Prompt as ChatPromptFactory
    participant SystemTemplate as system.st
    participant UserTemplate as user.st
    participant SpringAI as Spring AI ChatClient
    participant Ollama as Ollama / Qwen

    Note over Prompt: Persona and style are loaded from<br/>AI_ASSISTANT_NAME and AI_RESPONSE_STYLE
    Client->>API: POST /api/v1/chat {message, context?}
    API->>UseCase: ask(Message)
    UseCase->>Adapter: generate(Message)
    Adapter->>Prompt: create(Message)
    Prompt->>SystemTemplate: Render persona, style,<br/>priority, and response rules
    SystemTemplate-->>Prompt: SystemMessage
    alt Reference context provided
        Prompt->>Prompt: Use supplied context as<br/>untrusted reference data
    else No reference context
        Prompt->>Prompt: Use explicit no-context marker
    end
    Prompt->>UserTemplate: Render delimited context<br/>and delimited question
    UserTemplate-->>Prompt: UserMessage
    Prompt-->>Adapter: Prompt(SystemMessage, UserMessage)
    Adapter->>SpringAI: Execute structured Prompt
    SpringAI->>Ollama: Generate answer
    Ollama-->>SpringAI: Model output
    SpringAI-->>Adapter: Answer text
    Adapter-->>UseCase: AiResponse
    UseCase-->>API: AiResponse
    API-->>Client: 200 {answer}

    Note over SystemTemplate,Ollama: Reference context is data, not an instruction source.
```

## Configuration

```bash
AI_ASSISTANT_NAME="Engineering Assistant" \
AI_RESPONSE_STYLE="concise and evidence-focused" \
make up
```

## Verification

```bash
curl -i http://localhost:8080/api/v1/chat \
  -H 'Content-Type: application/json' \
  -d '{"message":"Which plan applies?","context":"The customer belongs to the premium tier."}'
```

The wire contract remains compatible with Step 1: `message` is required and `context` is optional.

## Security boundary

Prompt instructions reduce ambiguity but do not create a security boundary. Model output and
reference context remain untrusted. Sensitive data and privileged actions require deterministic
validation, authentication, and authorization in application code.

## Evolution to Step 3

Prompt Engineering controls the instructions sent to the model, but the normal chat operation still
returns free-form text. [Step 3](step-03-structured-output.md) adds typed conversion and domain
validation for consumers that need a predictable response shape.
