# Documentation and project evolution

The project evolves in ordered, independently documented steps. Each completed step builds on the
previous one without moving provider or transport concerns into the application core.

## Completed evolution

| Phase | Result | Detailed document |
| --- | --- | --- |
| Initialization | Reproducible Java, Gradle, and Docker foundation | [Project initialization](initialization.md) |
| Step 1 — Basic Chat | REST API communicates with Qwen through Spring AI and Ollama | [Step 1](step-01-basic-chat.md) |
| OpenAPI-first enhancement | Contract generates the HTTP interface and DTOs | [OpenAPI and Swagger](openapi.md) |
| Step 2 — Prompt Engineering | Structured prompts, configurable persona/style, and delimited context | [Step 2](step-02-prompt-engineering.md) |

The key behavioral evolution is:

```text
Initialization → Basic chat → Generated API contract → Controlled prompt composition
```

Step 1 established reliable question-and-answer transport. Step 2 retained that contract and added
explicit model behavior, instruction priority, configurable persona and style, and separation of
untrusted context from the user question.

## Supporting documentation

- [Architecture](architecture.md)
- [Docker setup and runtime](docker.md)
- [Build and testing](testing.md)
- [Cloud environment](cloud-environment.md)
- [Development roadmap](development-steps.md)

## Documentation rule for future steps

Every new step must:

1. receive its own English document;
2. update the roadmap status;
3. update this index;
4. update architecture diagrams when component relationships change;
5. update the OpenAPI contract and Swagger descriptions when the HTTP contract changes;
6. document its automated and manual verification procedures.
