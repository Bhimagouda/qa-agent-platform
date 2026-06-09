# qa-agent-platform

An AI-powered QA automation platform that combines LLM-based agents, RAG-enriched context, an MCP tool server, and an existing API automation framework to generate, execute, and analyze test suites with minimal human intervention.

---

## Module Overview

### `agent-backend`
Spring Boot 3 service that acts as the central orchestrator. It hosts the agent execution engine, exposes REST and WebSocket APIs consumed by `agent-ui`, and coordinates calls to `mcp-server` and `rag-ingestion-service`. All LLM tool-calling pipelines are routed through this service.

### `agent-ui`
React/Vite single-page application that gives QA teams a real-time dashboard to trigger agent runs, monitor progress, inspect generated test cases, and review execution results streamed from `agent-backend` over WebSocket.

### `rag-ingestion-service`
Spring Batch service responsible for chunking and embedding test artifacts (OpenAPI specs, Postman collections, past test reports, requirement docs) into a vector store. Provides a retrieval API that `agent-backend` calls to give agents grounded, project-specific context.

### `mcp-server`
Model Context Protocol server built on Spring Boot. Exposes QA-specific tools (test runner trigger, result fetcher, coverage reporter, environment provisioner) as MCP-compliant tool definitions so that AI agents can invoke them through a standardized protocol without bespoke integration code.

### `n8n-workflows`
Repository of n8n workflow JSON definitions that wire together the platform's services into higher-level pipelines: CI-triggered regression runs, nightly full-suite executions, Slack/Jira notification flows, and on-demand test generation requests routed from external events.

### `api-automation` _(Git submodule)_
Existing standalone API automation framework ([github.com/Bhimagouda/api-automation](https://github.com/Bhimagouda/api-automation)).
Provides a REST Assured-based fluent HTTP DSL, TestNG integration, Lombok-powered POJOs, retry logic, ReportPortal reporting, and a MockServer client. This is included as a Git submodule so the mono-repo always pins a specific commit while the framework evolves independently.

Maven coordinates: `org.qa:api-automation:1.0-SNAPSHOT`

---

## Planned Build Order

The modules must be built in dependency order:

```
1. api-automation           # build the submodule JAR first (mvn install inside it)
2. rag-ingestion-service    # no internal deps; ingests test artifacts
3. mcp-server               # exposes QA tools over MCP
4. agent-backend            # depends on rag-ingestion-service and mcp-server contracts
5. agent-ui                 # built separately (npm); consumes agent-backend APIs
6. n8n-workflows            # deployed to n8n separately; no compile-time deps
```

**Step 1 – install api-automation into local Maven repo:**

```bash
cd api-automation && mvn clean install -DskipTests && cd ..
```

**Steps 2–4 – build all Spring Boot services via the parent POM:**

```bash
mvn clean install
```

**Step 5 – build the UI:**

```bash
cd agent-ui && npm install && npm run build
```

**After a fresh clone, init the submodule first:**

```bash
git submodule update --init --recursive
```

---

## Module Interaction Map

```
                         ┌─────────────────┐
   User / CI Pipeline ──▶│   agent-ui       │  (React dashboard)
                         └────────┬────────┘
                                  │ REST / WebSocket
                         ┌────────▼────────┐
                    ┌────│  agent-backend   │────┐
                    │    └────────┬────────┘    │
                    │             │              │
          MCP calls │   RAG context│             │ test execution
                    │             │              │
          ┌─────────▼──┐  ┌───────▼──────────┐  │
          │ mcp-server  │  │rag-ingestion-svc │  │
          │ (tool APIs) │  │ (vector store)   │  │
          └─────────────┘  └──────────────────┘  │
                                                  │
                         ┌────────────────────────▼┐
                         │     api-automation       │
                         │  (REST Assured / TestNG  │
                         │   / ReportPortal)        │
                         └──────────────────────────┘

          n8n-workflows orchestrate all of the above via HTTP
          triggers and webhooks, acting as the external event bus.
```

### Key data flows

| Flow | Path |
|---|---|
| Agent generates a test | `agent-backend` → `api-automation` → executes against target API |
| Agent needs context | `agent-backend` → `rag-ingestion-service` retrieval endpoint |
| Agent invokes a QA tool | `agent-backend` → `mcp-server` MCP tool call |
| CI triggers nightly suite | `n8n-workflow` → `agent-backend` REST trigger → `api-automation` |
| Results fed back for RAG | `api-automation` ReportPortal reporters → `rag-ingestion-service` ingestion endpoint |
| Human monitors run | `agent-ui` WebSocket stream ← `agent-backend` |

---

## Requirements

| Toolchain | Version |
|---|---|
| Java | 21 |
| Maven | 3.9+ |
| Node.js | 20+ |
| Docker | 24+ (for local vector store and n8n) |
| Spring Boot | 3.3.4 |

---

## AI Integration — Gemini Setup

Test case generation is powered by the **Google Gemini API**. You need a free API key from Google AI Studio.

### 1. Get a Gemini API Key

1. Go to [https://aistudio.google.com/app/apikey](https://aistudio.google.com/app/apikey)
2. Sign in with your Google account
3. Click **Create API key**
4. Copy the key — it starts with `AIza...`

### 2. Set the Environment Variable

The backend reads the key from `GEMINI_API_KEY` at runtime. **Never put the key in `application.yml`.**

**Mac / Linux:**
```bash
export GEMINI_API_KEY=AIzaYour_Key_Here
```

**Windows — Command Prompt:**
```cmd
set GEMINI_API_KEY=AIzaYour_Key_Here
```

**Windows — PowerShell:**
```powershell
$env:GEMINI_API_KEY="AIzaYour_Key_Here"
```

### 3. Start the Backend

```bash
cd agent-backend
export GEMINI_API_KEY=AIzaYour_Key_Here   # Mac/Linux
mvn spring-boot:run
```

### 4. Mock Mode (no API key needed)

Set `ai.mock-mode: true` in `application.yml` to return built-in test cases without calling Gemini:

```yaml
ai:
  mock-mode: true
```

Mock mode is useful for:
- Local UI development
- Running without an internet connection
- Testing the pipeline without consuming API quota

### 5. Generate Test Cases — curl Example

```bash
curl -X POST http://localhost:8080/api/agent/test-cases/generate \
  -H "Content-Type: application/json" \
  -d '{"requirement": "User should be able to pay credit card bill using net banking"}'
```

**Example response:**

```json
{
  "feature": "Credit Card Bill Payment",
  "testCases": [
    {
      "title": "Successful payment with valid account and sufficient balance",
      "priority": "High",
      "type": "positive",
      "steps": [
        "Authenticate with valid credentials",
        "Navigate to credit card bill payment",
        "Enter a valid amount within the outstanding balance",
        "Confirm the payment"
      ],
      "expectedResult": "HTTP 200 — payment processed, transaction ID returned, balance updated",
      "automationCandidate": true
    },
    {
      "title": "Payment fails when source account has insufficient funds",
      "priority": "High",
      "type": "negative",
      "steps": [
        "Authenticate with valid credentials",
        "Set source account balance to less than the payment amount",
        "Submit payment request",
        "Observe the response"
      ],
      "expectedResult": "HTTP 422 — error message: 'Insufficient funds in source account'",
      "automationCandidate": true
    }
  ]
}
```

**Error response when API key is missing:**

```json
{
  "error": "AI_PROVIDER_FAILED",
  "message": "GEMINI_API_KEY environment variable is not set.",
  "provider": "gemini"
}
```

---

## RAG — Retrieval-Augmented Generation

RAG lets the agent use your project's own documentation when generating test cases.
Instead of relying only on the business requirement, the agent retrieves relevant
API specs, error codes, and field definitions and injects them into the prompt.

### How it works

```
1. You ingest a document  →  text is split into chunks  →  each chunk is embedded
2. User submits requirement →  requirement is embedded  →  top-N similar chunks retrieved
3. Chunks are injected into the AI prompt alongside the requirement
4. AI generates test cases that reference real endpoints/fields from your docs
```

### Enable / disable RAG

In `application.yml`:
```yaml
rag:
  enabled: true      # set false to skip RAG entirely
  max-results: 5     # max chunks to retrieve per requirement
  max-chunk-size: 800
  max-overlap: 100
```

### 1. Ingest a document

```bash
curl -X POST http://localhost:8080/api/rag/ingest-text \
  -H "Content-Type: application/json" \
  -d '{
    "documentName": "payment-api-doc",
    "content": "The Payment API POST /api/payments accepts cardNumber, amount, currency. Returns transactionId on success (HTTP 200). Returns HTTP 422 for invalid card, HTTP 402 for insufficient funds, HTTP 409 for duplicate transaction."
  }'
```

**Response:**
```json
{
  "documentName": "payment-api-doc",
  "chunksCreated": 1,
  "status": "INGESTED"
}
```

### 2. Search the vector store

```bash
curl -X POST http://localhost:8080/api/rag/search \
  -H "Content-Type: application/json" \
  -d '{"query": "invalid card payment error", "maxResults": 3}'
```

**Response:**
```json
{
  "query": "invalid card payment error",
  "results": [
    {
      "documentName": "payment-api-doc",
      "chunkIndex": 0,
      "score": 0.874,
      "content": "The Payment API POST /api/payments accepts cardNumber..."
    }
  ]
}
```

### 3. Generate test cases with RAG context

Same endpoint — RAG runs automatically in the background:

```bash
curl -X POST http://localhost:8080/api/agent/test-cases/generate \
  -H "Content-Type: application/json" \
  -d '{"requirement": "payment should fail for invalid credit card"}'
```

The AI will now reference `/api/payments`, `HTTP 422`, `cardNumber` etc. from your ingested doc
instead of guessing.

---

## Qdrant — Persistent Vector Store

By default RAG uses an **in-memory** store that resets on every restart.
Switch to **Qdrant** so your ingested documents survive restarts.

### 1. Start Qdrant with Docker

A `docker-compose.yml` is provided at the repo root:

```bash
docker-compose up -d qdrant
```

This starts a single Qdrant container with:
- REST API on `http://localhost:6333`
- gRPC API on `localhost:6334`
- Persistent storage in a named Docker volume (`qdrant_storage`)

To stop (data is kept in the volume):
```bash
docker-compose down
```

To stop and delete all stored data:
```bash
docker-compose down -v
```

### 2. Verify Qdrant is running

Open the Qdrant dashboard in your browser:
```
http://localhost:6333/dashboard
```

Or check via curl:
```bash
curl http://localhost:6333/healthz
# expected: {"status":"ok"}
```

### 3. Configure the backend to use Qdrant

In `agent-backend/src/main/resources/application.yml`, ensure:

```yaml
qdrant:
  host: localhost
  port: 6334         # gRPC — used by langchain4j embedding store
  rest-port: 6333    # REST — used for collection management
  collection-name: qa_knowledge_base

rag:
  store-type: qdrant   # switch to: in-memory if you want the old behaviour
```

To fall back to in-memory (no Docker required), set:
```yaml
rag:
  store-type: in-memory
```

### 4. Start the backend

The backend will automatically:
- Connect to Qdrant on startup
- Create the `qa_knowledge_base` collection if it does not exist
- Print a clear error with Docker instructions if Qdrant is unreachable

```bash
cd agent-backend
mvn spring-boot:run
```

You should see in the logs:
```
[RAG] Connecting to Qdrant at http://localhost:6333
[RAG] Created Qdrant collection 'qa_knowledge_base' (384-dim Cosine)
[RAG] Qdrant store ready. Collection: 'qa_knowledge_base' (gRPC port 6334)
```

Or on a second start (collection already exists):
```
[RAG] Qdrant collection 'qa_knowledge_base' already exists
[RAG] Qdrant store ready. Collection: 'qa_knowledge_base' (gRPC port 6334)
```

### 5. Ingest a document

Same endpoint as before — no client-side changes needed:

```bash
curl -X POST http://localhost:8080/api/rag/ingest-text \
  -H "Content-Type: application/json" \
  -d '{
    "documentName": "payment-api-doc",
    "content": "POST /api/payments accepts cardNumber, amount, currency. Returns transactionId on success (HTTP 200). HTTP 422 for invalid card, HTTP 402 for insufficient funds."
  }'
```

**Response:**
```json
{ "documentName": "payment-api-doc", "chunksCreated": 1, "status": "INGESTED" }
```

### 6. Verify data persists across restarts

```bash
# Ingest a document
curl -X POST http://localhost:8080/api/rag/ingest-text \
  -H "Content-Type: application/json" \
  -d '{"documentName": "test-persistence", "content": "This document should survive a restart."}'

# Check the count (should be > 0)
curl http://localhost:8080/api/rag/health
# { "storeType": "qdrant", "healthy": true, "collectionName": "qa_knowledge_base", "documentsCount": 1 }

# Restart the backend (Ctrl+C, then mvn spring-boot:run again)

# Search — results should still be returned
curl -X POST http://localhost:8080/api/rag/search \
  -H "Content-Type: application/json" \
  -d '{"query": "survive restart", "maxResults": 3}'
```

### 7. RAG health check (new endpoint)

```bash
curl http://localhost:8080/api/rag/health
```

**Response (Qdrant):**
```json
{
  "storeType": "qdrant",
  "healthy": true,
  "collectionName": "qa_knowledge_base",
  "documentsCount": 42
}
```

**Response (in-memory):**
```json
{
  "storeType": "in-memory",
  "healthy": true,
  "collectionName": "in-memory",
  "documentsCount": 12
}
```

`documentsCount` is the number of stored vector chunks (one document may produce several chunks).

### 8. Clear the vector store (new endpoint)

```bash
curl -X DELETE http://localhost:8080/api/rag/clear
# HTTP 204 No Content
```

For Qdrant this deletes and recreates the collection. For in-memory it resets the store.
Use this to start fresh before a new ingest cycle.

---

## Document Upload Ingestion

Upload real files directly into the RAG store instead of copy-pasting text.
Supported formats: `.txt`, `.md`, `.json`, `.yaml`, `.yml`, `.pdf`

### Endpoint

```
POST /api/rag/ingest-file
Content-Type: multipart/form-data
```

**Form fields:**

| Field | Required | Description |
|---|---|---|
| `file` | Yes | File to upload (max 10 MB) |
| `documentName` | Yes | Unique document key in the vector store |
| `documentType` | No | `API_SPEC` \| `REQUIREMENT` \| `TEST_CASE` \| `FRAMEWORK_DOC` \| `BUG_HISTORY` \| `OTHER` |

### Upload a Swagger / OpenAPI JSON

```bash
curl -X POST http://localhost:8080/api/rag/ingest-file \
  -F "file=@swagger.json" \
  -F "documentName=payment-swagger" \
  -F "documentType=API_SPEC"
```

**Response:**
```json
{
  "documentName": "payment-swagger",
  "chunksCreated": 12,
  "status": "INGESTED"
}
```

### Upload a Markdown requirement doc

```bash
curl -X POST http://localhost:8080/api/rag/ingest-file \
  -F "file=@payment-requirements.md" \
  -F "documentName=payment-requirements" \
  -F "documentType=REQUIREMENT"
```

### Upload a PDF

```bash
curl -X POST http://localhost:8080/api/rag/ingest-file \
  -F "file=@api-guide.pdf" \
  -F "documentName=api-guide" \
  -F "documentType=FRAMEWORK_DOC"
```

> **Note:** PDF text extraction only works for text-based PDFs. Scanned image PDFs return HTTP 400 with message _"Extracted text is empty — file may be a scanned image PDF"_.

### List all ingested documents

```bash
curl http://localhost:8080/api/rag/documents
```

**Response:**
```json
{
  "documents": [
    {
      "documentName": "payment-swagger",
      "documentType": "API_SPEC",
      "fileName": "swagger.json",
      "chunks": 12,
      "createdAt": "2024-01-15T10:30:00Z"
    },
    {
      "documentName": "payment-requirements",
      "documentType": "REQUIREMENT",
      "fileName": "payment-requirements.md",
      "chunks": 4,
      "createdAt": "2024-01-15T10:35:00Z"
    }
  ]
}
```

### Delete a document

Removes all chunks for the named document from the vector store.

```bash
curl -X DELETE "http://localhost:8080/api/rag/documents/payment-swagger"
# HTTP 204 No Content
```

> **Note:** Delete is only supported for the Qdrant store. Calling it with `rag.store-type: in-memory` returns HTTP 400 with an instruction to switch to Qdrant.

### Error responses

**Unsupported file type:**
```bash
curl -X POST http://localhost:8080/api/rag/ingest-file \
  -F "file=@data.xlsx" \
  -F "documentName=data"
# HTTP 400
```
```json
{
  "status": 400,
  "error": "Agent Error",
  "message": "Unsupported file type: '.xlsx'. Supported types: .txt  .md  .json  .yaml  .yml  .pdf"
}
```

**File exceeds 10 MB:**
```json
{
  "status": 413,
  "error": "File Too Large",
  "message": "Uploaded file exceeds the maximum allowed size of 10MB"
}
```

---

## QA Agent Orchestration — POST /api/agent/run

A single endpoint that drives the full QA pipeline: RAG context retrieval → test case
generation → automation code generation → write to framework → run tests.

### How this differs from the individual endpoints

| Individual endpoints | POST /api/agent/run |
|---|---|
| One call per step | One call for the whole pipeline |
| You wire outputs manually | State threads automatically (test cases feed into code gen) |
| No visibility into pipeline progress | Every step has name, status, timing, summary, errorMessage |
| No prerequisite checks | Rejects impossible sequences (e.g. write without generate) |
| Error stops everything | Downstream steps are skipped; partial result still returned |
| No guidance on next action | `nextSuggestedAction` tells you what to do next |

The underlying business logic is **not duplicated** — the orchestrator delegates entirely
to the existing service layer. LangChain4j's RAG infrastructure (vector store, embedding
model) is the foundation for the `RAG_SEARCH` step.

### Supported actions

| Value | What it does |
|---|---|
| `GENERATE_TEST_CASES` | Calls the AI to produce test cases |
| `GENERATE_AUTOMATION_CODE` | Converts test cases to Java RestAssured code |
| `WRITE_TO_FRAMEWORK` | Writes the generated file into the api-automation project |
| `RUN_TESTS` | Executes `mvn clean test` inside the framework |

Prerequisite rules (validated before the pipeline starts):
- `GENERATE_AUTOMATION_CODE` requires `GENERATE_TEST_CASES`
- `WRITE_TO_FRAMEWORK` requires `GENERATE_AUTOMATION_CODE`
- `RUN_TESTS` requires `WRITE_TO_FRAMEWORK`

### Example 1 — Generate test cases only

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "User should be able to pay credit card bill via net banking",
    "actions": ["GENERATE_TEST_CASES"],
    "useRag": true
  }'
```

**Response:**
```json
{
  "status": "COMPLETED",
  "steps": [
    {
      "name": "RAG_SEARCH",
      "status": "COMPLETED",
      "summary": "Retrieved 3 context chunk(s) (1240 chars)",
      "startedAt": "2024-01-15T10:30:00Z",
      "completedAt": "2024-01-15T10:30:00.120Z"
    },
    {
      "name": "GENERATE_TEST_CASES",
      "status": "COMPLETED",
      "summary": "Generated 8 test cases for feature 'Credit Card Bill Payment'",
      "startedAt": "2024-01-15T10:30:00.121Z",
      "completedAt": "2024-01-15T10:30:02.800Z"
    }
  ],
  "testCases": {
    "feature": "Credit Card Bill Payment",
    "testCases": [...]
  },
  "nextSuggestedAction": "Generate automation code: add \"GENERATE_AUTOMATION_CODE\" to actions."
}
```

### Example 2 — Generate test cases + automation code

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "User should be able to pay credit card bill via net banking",
    "actions": ["GENERATE_TEST_CASES", "GENERATE_AUTOMATION_CODE"],
    "useRag": true
  }'
```

Both `testCases` and `automationCode` are populated in the response.
`nextSuggestedAction` will tell you to add `WRITE_TO_FRAMEWORK` next.

### Example 3 — Full pipeline up to write file

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "User should be able to pay credit card bill via net banking",
    "actions": ["GENERATE_TEST_CASES", "GENERATE_AUTOMATION_CODE"],
    "useRag": true,
    "writeToFramework": true
  }'
```

`writeToFramework: true` is a shortcut that automatically adds `WRITE_TO_FRAMEWORK`
to the actions list. The generated Java file is written to the api-automation framework.

### Example 4 — Full pipeline including test run

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "User should be able to pay credit card bill via net banking",
    "actions": ["GENERATE_TEST_CASES", "GENERATE_AUTOMATION_CODE"],
    "useRag": true,
    "writeToFramework": true,
    "runTests": true
  }'
```

### Validation error — missing prerequisite

```bash
curl -X POST http://localhost:8080/api/agent/run \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "pay bill",
    "actions": ["GENERATE_AUTOMATION_CODE"]
  }'
```
```json
{
  "status": 400,
  "error": "Agent Error",
  "message": "GENERATE_AUTOMATION_CODE requires GENERATE_TEST_CASES to also be in actions (automation code needs test cases as input)."
}
```
