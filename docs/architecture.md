# Architecture – qa-agent-platform

## Goals

1. Let AI agents autonomously generate, refine, and execute API test suites.
2. Ground agent decisions in real project context via RAG (specs, past results, requirements).
3. Expose all QA capabilities as MCP tools so any MCP-compatible agent can invoke them.
4. Give QA teams a real-time UI and an event-driven pipeline via n8n without custom glue code.

---

## High-Level Architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                            External Triggers                                │
│          CI/CD (GitHub Actions, Jenkins)   •   n8n-workflows                │
└───────────────────────────────┬─────────────────────────────────────────────┘
                                │ HTTP / Webhook
                    ┌───────────▼───────────┐
                    │     agent-backend      │  ← Spring Boot 3, Java 21
                    │  ┌─────────────────┐  │
                    │  │  Agent Engine   │  │  (LangChain4j / Spring AI)
                    │  │  Tool Router    │  │
                    │  │  WS Event Bus   │  │
                    │  └────────┬────────┘  │
                    └──┬────────┼───────────┘
                       │        │
          MCP calls    │        │  RAG context queries
                       │        │
         ┌─────────────▼──┐   ┌─▼─────────────────────┐
         │   mcp-server    │   │  rag-ingestion-service  │
         │  (MCP tools)    │   │  (embed + retrieve)     │
         └─────────────────┘   └────────────────────────┘
                                          ▲
                                          │ ingest results
                    ┌─────────────────────┴──────────────┐
                    │        automation-framework         │
                    │  REST Assured · BDD · WireMock      │
                    │  JSON Schema validator · Reporters  │
                    └────────────────────────────────────┘

                    ┌────────────────────────────────────┐
                    │           agent-ui                  │
                    │  React dashboard (WebSocket stream) │
                    └────────────────────────────────────┘
```

---

## Component Responsibilities

### agent-backend

| Concern | Detail |
|---|---|
| Agent orchestration | Manages multi-step agent loops; decides when to call RAG, MCP tools, or the automation framework |
| REST API | Exposes `/api/agents`, `/api/runs`, `/api/results` for UI and n8n |
| WebSocket | Streams live run events to `agent-ui` |
| LLM integration | Calls an LLM provider (OpenAI / Anthropic / local) via configurable adapter |
| Security | JWT authentication on all external endpoints |

### rag-ingestion-service

| Concern | Detail |
|---|---|
| Ingestion pipeline | Spring Batch jobs parse OpenAPI specs, Postman collections, JUnit XML reports |
| Embedding | Chunks documents and calls an embeddings endpoint; stores vectors in a vector DB (Qdrant / PGVector) |
| Retrieval API | `/api/retrieve?query=…` returns top-k relevant chunks for agent context injection |

### mcp-server

| Concern | Detail |
|---|---|
| Protocol | Implements MCP over HTTP (SSE transport) |
| Exposed tools | `run_test_suite`, `get_test_results`, `create_test_case`, `get_api_coverage`, `provision_environment` |
| Auth | MCP bearer token verified against agent-backend |

### api-automation _(Git submodule – org.qa:api-automation:1.0-SNAPSHOT)_

| Concern | Detail |
|---|---|
| REST DSL | REST Assured 5 builders pre-configured with auth, base URL, and retry via `APIRetryHandler` |
| Request/response | `APIRequestBuilder` / `APIResponseHandler` interfaces with `RestAssured*` implementations |
| POJOs | Lombok-powered request/response models; Jackson for serialisation |
| Mocking | `MockServerClient` wrapper for MockServer-based stub management |
| Reporting | ReportPortal TestNG agent + Logback logger; results pushed to ReportPortal |
| Test runner | TestNG (`testng.xml`) orchestrates suites; `Awaitility` for async assertions |

### agent-ui

| Concern | Detail |
|---|---|
| Dashboard | Lists agent runs, status, and last result |
| Live stream | WebSocket consumer renders real-time log output |
| Trigger | Manual test-generation and run-trigger controls |

### n8n-workflows

| Concern | Detail |
|---|---|
| CI integration | Listens for GitHub push events, calls agent-backend trigger endpoint |
| Notifications | Posts run summaries to Slack / creates Jira issues on failure |
| Scheduling | Nightly cron to run full regression suite |

---

## Technology Choices

| Layer | Technology | Reason |
|---|---|---|
| Java services | Java 21, Spring Boot 3.3 | Virtual threads, records, pattern matching |
| API testing | REST Assured 5 (via api-automation submodule) | Already in use; avoids rebuilding the wheel |
| Test runner | TestNG 7 (via api-automation submodule) | Existing suite configuration |
| Mocking | MockServer (via api-automation submodule) | Already integrated in the framework |
| Vector store | Qdrant (Docker) | Fast ANN search, simple REST API |
| Agent framework | LangChain4j / Spring AI | Java-native LLM tooling |
| MCP | Custom Spring Boot MCP server | Full control over tool definitions |
| UI | React + Vite | Fast dev experience, small bundle |
| Workflows | n8n (self-hosted Docker) | No-code / low-code pipelines, easy HTTP integration |

---

## Deployment Topology (local dev)

```
docker-compose up
  ├── qdrant          :6333
  ├── n8n             :5678
  └── postgres        :5432

mvn spring-boot:run (each service)
  ├── agent-backend          :8080
  ├── rag-ingestion-service  :8081
  └── mcp-server             :8082

npm run dev
  └── agent-ui               :5173
```

---

## Open Decisions

- [ ] LLM provider: OpenAI GPT-4o vs Anthropic Claude vs local Ollama
- [ ] Vector store: Qdrant vs PGVector (depends on existing Postgres footprint)
- [ ] MCP transport: HTTP+SSE vs stdio (stdio simpler for local agent, SSE needed for remote)
- [ ] Auth strategy: JWT vs API key for internal service-to-service calls
- [ ] Result storage: Postgres vs object storage (S3/MinIO) for large test artifacts
