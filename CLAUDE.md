# CLAUDE.md — QA Agent Platform

Complete context for AI coding sessions. Read this before asking questions.

---

## What This Project Is

AI-powered QA automation platform. Takes a plain-English requirement → generates test cases → generates RestAssured/TestNG Java code → writes it into an existing API automation framework → runs Maven → returns test results.

**User:** Bhimagouda Patil — QA engineer, comfortable with Java/Spring, learning React.

---

## Module Map

```
qa-agent-platform/            ← mono-repo root (parent pom.xml)
├── agent-backend/            ← Spring Boot 3 service, port 8080 (MAIN FOCUS)
├── agent-ui/                 ← React 18 + Vite, port 5173
├── api-automation/           ← Git submodule — existing RestAssured/TestNG framework
│   └── (path on disk: /Users/bhimagoudapatil/Desktop/repos/api-automation)
├── rag-ingestion-service/    ← Spring Batch (not yet built out)
├── mcp-server/               ← Spring Boot MCP server (not yet built out)
└── n8n-workflows/            ← n8n workflow JSON definitions (not yet built out)
```

Only `agent-backend` and `agent-ui` are actively developed. The others are scaffolded.

---

## Toolchain

| Tool | Version |
|---|---|
| Java | 21 |
| Maven | 3.9+ |
| Node.js | 20+ |
| Spring Boot | 3.3.4 |
| React | 18 |
| Vite | latest |

---

## How to Start Services

**Backend:**
```bash
cd agent-backend
mvn spring-boot:run
# Starts on http://localhost:8080
# .env is auto-loaded by spring-dotenv — no export needed
```

**Frontend:**
```bash
cd agent-ui
npm run dev
# Starts on http://localhost:5173
# Vite proxies /api/* → http://localhost:8080 (no CORS issues)
```

**API keys** live in `agent-backend/.env` (gitignored):
```
GEMINI_API_KEY=AIza...
GROQ_API_KEY=gsk_...
```
spring-dotenv (me.paulschwarz:spring-dotenv:4.0.0) loads .env into Spring's property system at startup. Keys are injected via `@Value("${GEMINI_API_KEY:}")` — NOT `System.getenv()`.

---

## agent-backend — Full Package Structure

```
com.qaagent.backend
├── AgentBackendApplication.java          @SpringBootApplication @ConfigurationPropertiesScan
│
├── ai/
│   ├── client/
│   │   ├── AiClient.java                 interface: String generate(String prompt)
│   │   ├── GeminiClient.java             Gemini REST impl
│   │   ├── GroqClient.java               Groq REST impl (OpenAI-compatible)
│   │   └── AiClientRouter.java           routes to primary, auto-falls back on rate-limit/timeout
│   ├── parser/
│   │   └── AiResponseParser.java         strips markdown fences, extracts JSON, deserializes
│   ├── prompt/
│   │   └── TestCasePromptBuilder.java    builds the prompt with optional RAG context block
│   └── validator/
│       └── AiJsonValidator.java          validates the deserialized AI response fields
│
├── config/
│   ├── AiConfig.java                     @ConfigurationProperties(prefix="ai")
│   ├── AutomationFrameworkConfig.java    @ConfigurationProperties(prefix="automation.framework")
│   └── WebConfig.java                    CORS — allows http://localhost:5173
│
├── controller/
│   ├── AgentController.java              POST /api/agent/test-cases/generate
│   │                                     POST /api/agent/automation-code/generate
│   └── FrameworkController.java          GET  /api/agent/framework/scan
│                                         POST /api/agent/framework/write-test
│                                         POST /api/agent/framework/run-tests
│
├── dto/                                  all Java records
│   ├── GenerateTestCasesRequest.java     { requirement: String (@NotBlank) }
│   ├── GenerateTestCasesResponse.java    { feature, testCases }
│   ├── TestCase.java                     { title, priority, type, steps, expectedResult, automationCandidate }
│   ├── GenerateAutomationCodeRequest.java { feature, testCases }
│   ├── GenerateAutomationCodeResponse.java { className, relativePath, code }
│   ├── WriteTestRequest.java             { className, relativePath, code }
│   ├── FrameworkScanResponse.java        { valid, pomFound, srcMainFound, srcTestFound, testngFound, testPackages, frameworkPackages }
│   ├── RunTestsResponse.java             { status, exitCode, output }
│   ├── AiErrorResponse.java              { error, message, provider } — 502 responses
│   └── ErrorResponse.java               { status, error, message } — 400/403/500 responses
│
├── exception/
│   ├── AiProviderException.java          RuntimeException with errorCode + provider fields
│   ├── AgentException.java               general business error → 400
│   ├── PathTraversalException.java       path attack → 403
│   └── GlobalExceptionHandler.java       @RestControllerAdvice — maps all exceptions to HTTP
│
├── rag/
│   ├── config/
│   │   └── RagConfig.java               @Configuration @ConfigurationProperties(prefix="rag")
│   │                                    Beans: EmbeddingModel, EmbeddingStore<TextSegment>
│   ├── controller/
│   │   └── RagController.java           POST /api/rag/ingest-text
│   │                                    POST /api/rag/search
│   ├── dto/
│   │   ├── DocumentUploadRequest.java   { documentName, content }
│   │   ├── DocumentIngestResponse.java  { documentName, chunksCreated, status }
│   │   ├── RagSearchRequest.java        { query, maxResults }
│   │   └── RagSearchResponse.java       { query, results: List<Result{ documentName, chunkIndex, score, content }> }
│   └── service/
│       ├── DocumentIngestionService.java splits → embeds → stores chunks
│       ├── RagSearchService.java         search(RagSearchRequest) + findRelevant() for internal use
│       └── RagContextService.java        buildContext(requirement) → formatted string for prompt
│
├── service/
│   ├── TestCaseGeneratorService.java     orchestrates: RAG → prompt → AI → parse → validate
│   ├── AutomationCodeGeneratorService.java MOCKED — StringBuilder Java class generator
│   └── FrameworkService.java             scan / writeTest (with .bak backup) / runTests (ProcessBuilder)
│
└── util/
    └── PathValidator.java               rejects ".." in relativePath, enforces staying inside frameworkRoot
```

---

## All REST API Endpoints

### Agent endpoints

**POST /api/agent/test-cases/generate**
```json
// Request
{ "requirement": "User should login with OTP" }

// Response 200
{
  "feature": "OTP Login",
  "testCases": [
    {
      "title": "Successful login with valid OTP",
      "priority": "High",
      "type": "positive",
      "steps": ["Send OTP to valid mobile", "Submit OTP within expiry", "Verify login token returned"],
      "expectedResult": "HTTP 200 — access token returned",
      "automationCandidate": true
    }
  ]
}

// Response 502 (AI failure)
{ "error": "AI_PROVIDER_FAILED", "message": "...", "provider": "groq" }
```

**POST /api/agent/automation-code/generate**
```json
// Request — same shape as test-cases response
{ "feature": "OTP Login", "testCases": [...] }

// Response 200
{ "className": "OtpLoginApiTest", "relativePath": "src/test/java/qa/test/OtpLoginApiTest.java", "code": "package qa.test;\n..." }
```

### Framework endpoints

**GET /api/agent/framework/scan**
```json
// Response 200
{ "valid": true, "pomFound": true, "srcMainFound": true, "srcTestFound": true, "testngFound": true, "testPackages": ["qa.test"], "frameworkPackages": ["qa.core"] }
```

**POST /api/agent/framework/write-test**
```json
// Request — same shape as automation-code response
{ "className": "OtpLoginApiTest", "relativePath": "src/test/java/qa/test/OtpLoginApiTest.java", "code": "..." }
// Response 204 No Content
```

**POST /api/agent/framework/run-tests**
```json
// Response 200
{ "status": "PASSED", "exitCode": 0, "output": "[INFO] BUILD SUCCESS\n..." }
```

### RAG endpoints

**POST /api/rag/ingest-text**
```json
// Request
{ "documentName": "payment-api-doc", "content": "POST /api/payments accepts cardNumber, amount..." }

// Response 200
{ "documentName": "payment-api-doc", "chunksCreated": 3, "status": "INGESTED" }
```

**POST /api/rag/search**
```json
// Request
{ "query": "invalid card payment error", "maxResults": 3 }

// Response 200
{
  "query": "invalid card payment error",
  "results": [
    { "documentName": "payment-api-doc", "chunkIndex": 0, "score": 0.874, "content": "..." }
  ]
}
```

---

## AI Provider Architecture

### Providers

**Groq** (primary by default — `ai.test-case-provider: groq`):
- URL: `https://api.groq.com/openai/v1/chat/completions`
- Auth: `Authorization: Bearer GROQ_API_KEY`
- Model: `llama-3.3-70b-versatile`
- Request format: OpenAI messages format

**Gemini** (automatic fallback):
- URL: `https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={apiKey}`
- Model: `gemini-2.0-flash-lite` (free tier: 30 RPM)
- Request format: `{ "contents": [{"parts": [{"text": prompt}]}], "generationConfig": {...} }`

### Routing logic (AiClientRouter)

```
generate(prompt)
  → try primary.generate(prompt)
  → catch AiProviderException where errorCode IN {RATE_LIMITED, TIMEOUT, REQUEST_FAILED}
      → fallback.generate(prompt)
  → other errors (MISSING_API_KEY, API_ERROR for 401/403) propagate immediately
```

### Error codes in AiProviderException

| Code | Meaning |
|---|---|
| MISSING_API_KEY | API key env var is blank |
| RATE_LIMITED | HTTP 429 from provider |
| API_ERROR | HTTP 4xx/5xx (non-retryable) |
| TIMEOUT | Java HttpClient timeout |
| REQUEST_FAILED | Network/IO failure |
| INVALID_JSON | AI returned unparseable JSON |
| INVALID_RESPONSE | Parsed JSON failed field validation |

### Mock mode

Set `ai.mock-mode: true` in application.yml. Returns 12 domain-aware test cases without calling any API. Useful for UI development and offline testing.

---

## RAG Architecture

### How it works

```
Ingest: text → split into chunks (800 chars, 100 overlap) → embed (AllMiniLmL6V2) → InMemoryEmbeddingStore
Query:  requirement → embed → cosine search → top-N chunks (score ≥ 0.5) → format as context block
Prompt: [context block] + [requirement] → AI
```

### Key classes

- **AllMiniLmL6V2QuantizedEmbeddingModel** — 22M param sentence-transformer, runs on CPU in-process via ONNX (~30MB jar), no API key
- **InMemoryEmbeddingStore** — singleton, reset on every backend restart
- **DocumentSplitters.recursive(800, 100)** — LangChain4j splitter, chunk size 800 chars, overlap 100
- **MIN_SCORE = 0.5** — chunks below this cosine similarity are ignored for context

### Known limitation

The in-memory store resets on every backend restart. User must re-ingest documents after each restart. Plan: replace with Qdrant for persistence (not implemented).

### Image ingestion

Not supported. AllMiniLmL6V2 is text-only. To use image docs: manually copy-paste the text content.

---

## automation-code generation — Current State

`AutomationCodeGeneratorService` is **fully mocked** — uses StringBuilder to generate a compilable Java RestAssured/TestNG class. No AI call is made.

Generated class:
- Package: `qa.test`
- Class name: feature words title-cased + "ApiTest" (e.g. "OTP Login" → `OtpLoginApiTest`)
- `@BeforeClass setup()` sets `RestAssured.baseURI` from system property `baseUrl` (default `http://localhost:8080`)
- One `@Test` method per test case, steps as comments, `TODO` for endpoint and request body
- Positive tests assert `200`, all others assert `400` (placeholder — real logic needed)

**Next step:** replace `generateCode()` body with an AI call; everything else stays.

---

## agent-ui — Component Structure

```
agent-ui/src/
├── App.jsx              root layout, 6-step pipeline indicator, Reset All button
├── App.css              all styles — pure custom CSS, no framework
├── main.jsx             ReactDOM.createRoot entry point
├── api/
│   └── agentApi.js      all fetch() calls to localhost:8080
└── components/
    ├── FrameworkScanner.jsx      Step 1 — scans api-automation directory
    ├── RagIngestion.jsx          Step 2 — ingest docs + verify via search
    ├── RequirementInput.jsx      Step 3 — text input → generate test cases
    ├── TestCaseResults.jsx       Step 4 — shows generated test cases
    ├── AutomationCodeViewer.jsx  Step 5 — generates + shows code, writes to file
    └── TestExecutionPanel.jsx    Step 6 — runs Maven, shows log output
```

### State in App.jsx

```jsx
const [testCasesData, setTestCasesData] = useState(null);  // GenerateTestCasesResponse
const [codeData, setCodeData]           = useState(null);   // GenerateAutomationCodeResponse
const [ragReady, setRagReady]           = useState(false);  // true after first successful ingest
```

Pipeline step dots activate when: Step 1 always, Step 2 ragReady, Step 3 always, Step 4 testCasesData, Steps 5&6 codeData.

### CSS class naming conventions

- `.card` — white rounded panel with border and shadow
- `.btn-primary`, `.btn-secondary`, `.btn-reset`, `.btn-copy` — buttons
- `.textarea` — multi-line input
- `.input` — single-line input (same style as textarea)
- `.input-group` — label+input flex column wrapper
- `.error-box`, `.success-box`, `.info-box` — status banners
- `.status-badge`, `.badge-pass`, `.badge-fail` — result badges
- `.log-block` — dark terminal-style pre block for Maven output
- `.rag-doc-chip` — green pill showing ingested doc name + chunk count
- `.rag-result-card` — blue left border card for search results

### agentApi.js functions

```js
scanFramework()                                   // GET  /api/agent/framework/scan
generateTestCases(requirement)                    // POST /api/agent/test-cases/generate
generateAutomationCode(feature, testCases)        // POST /api/agent/automation-code/generate
writeTestFile(className, relativePath, code)      // POST /api/agent/framework/write-test
runTests()                                        // POST /api/agent/framework/run-tests
ingestDocument(documentName, content)             // POST /api/rag/ingest-text
searchRag(query, maxResults=5)                    // POST /api/rag/search
```

BASE_URL is hardcoded to `http://localhost:8080` (Vite proxy not used in the api file; Vite proxy is configured in vite.config.js for `/api/*` → `http://localhost:8080`).

---

## Configuration Reference (application.yml)

```yaml
server.port: 8080

automation.framework.path: /Users/bhimagoudapatil/Desktop/repos/api-automation
  # Change this path if the api-automation framework moves

ai.mock-mode: false               # true = skip AI, return built-in 12 test cases
ai.test-case-provider: groq       # groq | gemini — other is automatic fallback
ai.model.gemini: gemini-2.0-flash-lite
ai.model.groq: llama-3.3-70b-versatile
ai.temperature: 0.2
ai.max-output-tokens: 4096
ai.timeout-seconds: 60

rag.enabled: true
rag.max-results: 5                # max chunks retrieved per requirement
rag.max-chunk-size: 800           # chars per chunk
rag.max-overlap: 100              # overlap between adjacent chunks

management.endpoints.web.exposure.include: health, info
```

---

## api-automation Framework (Git Submodule)

- Repo: github.com/Bhimagouda/api-automation
- Local path: `/Users/bhimagoudapatil/Desktop/repos/api-automation`
- Maven coordinates: `org.qa:api-automation:1.0-SNAPSHOT`
- Stack: RestAssured + TestNG + Lombok
- Retry config in `app.properties`: maxRetries=3, delayInSeconds=2
- Generated test files go to: `src/test/java/qa/test/`
- Test run command: `mvn clean test`

After fresh clone:
```bash
git submodule update --init --recursive
cd api-automation && mvn clean install -DskipTests && cd ..
```

---

## Key Architectural Decisions

| Decision | Reason |
|---|---|
| `@Value("${GEMINI_API_KEY:}")` not `System.getenv()` | spring-dotenv loads .env into Spring properties, not OS env. System.getenv() doesn't see it. |
| AiClientRouter as concrete class, not interface | Avoids Spring ambiguous bean error when both GeminiClient and GroqClient implement AiClient. |
| `@ConfigurationPropertiesScan` on main class | Auto-discovers all `@ConfigurationProperties` classes without manual registration. |
| Groq as primary, Gemini as fallback | Gemini free tier hits 429 quickly in testing. Groq is more permissive. |
| `gemini-2.0-flash-lite` not `gemini-1.5-flash` | gemini-1.5-flash is deprecated/removed from the API (returns 404). |
| AllMiniLmL6V2 quantized embedding model | Runs fully local/in-process, no API key, fast enough for dev, 384-dim vectors. |
| InMemoryEmbeddingStore for now | Simplest path; Qdrant planned for persistence. Store resets on restart — by design for now. |
| MIN_SCORE = 0.5 for RAG retrieval | Filters out low-relevance chunks that add noise to the prompt. |
| ProcessBuilder with `/bin/sh -c "mvn clean test"` | Ensures system PATH (where mvn lives) is available to the child process on macOS/Linux. |
| PathValidator blocks ".." in relativePath | Prevents writing test files outside the automation framework directory. |
| `.bak` backup before overwriting test files | Never silently loses existing developer-edited test code. |

---

## Planned / Not Yet Implemented

- **Qdrant vector store** — replace InMemoryEmbeddingStore; data persists across restarts
- **AI-powered automation code generation** — replace StringBuilder template in AutomationCodeGeneratorService with an AI call
- **Image/PDF RAG ingestion** — AllMiniLmL6V2 is text-only; would need Gemini Vision to extract text first
- **WebSocket streaming** — agent-ui README mentions real-time progress; not wired up yet
- **rag-ingestion-service** — Spring Batch service for batch ingestion of OpenAPI specs, Postman collections; scaffolded but empty
- **mcp-server** — MCP protocol server for QA tools; scaffolded but empty
- **n8n-workflows** — CI/nightly automation pipelines; JSONs not written yet
