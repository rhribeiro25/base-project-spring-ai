| Etapa / capacidade | O que a IA consegue fazer | Ferramenta / tecnologia |
|---|---|---|
| **1. Chat básico** | Receber uma pergunta e gerar uma resposta | **Spring AI + Ollama + Qwen** |
| **2. Prompt Engineering** | Definir system prompts, instruções, templates e contexto | **Spring AI Prompt API** |
| **3. Structured Output** | Retornar objetos estruturados em vez de texto livre, como JSON/DTO Java | **Spring AI Structured Output** |
| **4. Tool Calling** | O LLM decide chamar funções Java, serviços, APIs etc. | **Spring AI Tool Calling** |
| **5. RAG** | Consultar seus próprios documentos/dados antes de responder | **Spring AI RAG + Embeddings** |
| **6. Vector Database** | Armazenar embeddings e fazer busca semântica | **PostgreSQL + pgvector** |
| **7. Memory** | Manter contexto e histórico das conversas | **Spring AI Chat Memory** |
| **8. MCP** | Conectar a IA de forma padronizada a ferramentas e fontes externas | **Spring AI MCP** |
| **9. Multi-model / Multi-provider** | Alternar entre diferentes modelos/providers | **Spring AI + Ollama / OpenAI / Anthropic etc.** |
| **10. Agent** | Receber um objetivo, escolher ferramentas, executar ações, observar resultados e continuar | **Spring AI + Tool Calling + Memory + MCP + orchestration** |