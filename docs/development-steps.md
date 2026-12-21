# Development roadmap

Steps are implemented in this order. A later capability must not be started before the preceding
step is complete and documented.

| Step / capability | Status | AI capability | Technology |
| --- | --- | --- | --- |
| **1. Basic Chat** | Complete | Receive a question and generate an answer | **Spring AI + Ollama + Qwen** |
| **2. Prompt Engineering** | Complete | Apply system prompts, instructions, templates, persona, style, and context | **Spring AI Prompt API** |
| **3. Structured Output** | Complete | Return structured objects instead of free text, such as JSON/Java DTOs | **Spring AI Structured Output** |
| **4. Tool Calling** | Complete | Select controlled Java functions, services, or APIs | **Spring AI Tool Calling** |
| **5. RAG** | Complete | Search project documents or data before answering | **Spring AI RAG + Embeddings** |
| **6. Vector Database** | Complete | Store embeddings and perform semantic search | **PostgreSQL + pgvector** |
| **7. Memory** | Complete | Retain bounded conversation context | **Spring AI Chat Memory** |
| **8. MCP** | Complete | Expose controlled tools through a standard protocol | **Spring AI MCP** |
| **9. Multi-model / Multi-provider** | Next | Switch between models and providers | **Spring AI + Ollama / OpenAI / Anthropic, etc.** |
| **10. Agent** | Planned | Accept a goal, select tools, act, observe results, and continue | **Spring AI + Tool Calling + Memory + MCP + orchestration** |

Completed-step details:

- [Project initialization](initialization.md)
- [Step 1 — Basic Chat](step-01-basic-chat.md)
- [Step 2 — Prompt Engineering](step-02-prompt-engineering.md)
- [Step 3 — Structured Output](step-03-structured-output.md)
- [Step 4 — Tool Calling](step-04-tool-calling.md)
- [Step 5 — Retrieval-Augmented Generation](step-05-rag.md)
- [Step 6 — PostgreSQL Vector Database](step-06-vector-database.md)
- [Step 7 — Conversation Memory](step-07-memory.md)
- [Step 8 — Model Context Protocol](step-08-mcp.md)

[Documentation and project evolution](project-evolution.md) explains how these phases relate.
