# n8n Workflows — QA Agent Platform

Integrate QA Agent Platform with n8n to automate test case generation inside your CI/nightly pipelines.

---

## Prerequisites

- **Agent backend** running on `http://localhost:8080`
- **n8n** running on `http://localhost:5678`

Start the backend:
```bash
cd agent-backend
mvn spring-boot:run
```

---

## 1. Open n8n

Open your browser and go to:
```
http://localhost:5678
```

---

## 2. Import the Workflow (Quickstart)

1. In n8n, click **+** → **Import from File**
2. Select `qa-agent-flow.json` from this folder
3. Click **Execute Workflow** to test it

The imported workflow contains:
- **Manual Trigger** → **Set Requirement** → **Run QA Agent** → **IF status == COMPLETED** → **Success** / **Handle Error**

---

## 3. Create a Workflow Manually

### Step 1: Add a Manual Trigger node
- Click **+** → search **Manual Trigger**
- This lets you run the workflow with a button click

### Step 2: Add a Set node — "Set Requirement"
- Click **+** → search **Set**
- Add these fields:

| Field | Type | Value |
|---|---|---|
| `requirement` | String | `Generate API test cases for payment processing` |
| `useRag` | Boolean | `true` |
| `generateTestCases` | Boolean | `true` |
| `generateAutomationCode` | Boolean | `true` |
| `writeToFramework` | Boolean | `false` |
| `runTests` | Boolean | `false` |

### Step 3: Add an HTTP Request node — "Run QA Agent"
- Click **+** → search **HTTP Request**
- Configure:

| Setting | Value |
|---|---|
| **Method** | `POST` |
| **URL** | `http://localhost:8080/api/n8n/qa-agent/run` |
| **Body Content Type** | `JSON` |
| **Specify Body** | `Using JSON` |

**JSON Body:**
```json
{
  "requirement": "{{ $json.requirement }}",
  "useRag": {{ $json.useRag }},
  "generateTestCases": {{ $json.generateTestCases }},
  "generateAutomationCode": {{ $json.generateAutomationCode }},
  "writeToFramework": {{ $json.writeToFramework }},
  "runTests": {{ $json.runTests }}
}
```

### Step 4: Add an IF node — "IF status == COMPLETED"
- Click **+** → search **IF**
- Add condition:
  - **Value 1:** `{{ $json.status }}`
  - **Operation:** equals
  - **Value 2:** `COMPLETED`

### Step 5: Add Set nodes for Success and Error branches
**Success branch (True):**
```
message = "Generated {{ $json.testCasesCount }} test cases for {{ $json.feature }}"
```

**Error branch (False):**
```
message = "Pipeline failed: {{ $json.error ? $json.error.message : $json.summary }}"
```

---

## 4. Workflow Nodes Explained

| Node | Type | Purpose |
|---|---|---|
| **Manual Trigger** | Trigger | Starts the workflow when you click "Execute Workflow" |
| **Set Requirement** | Set | Sets the requirement text and pipeline flags |
| **Run QA Agent** | HTTP Request | Calls `POST /api/n8n/qa-agent/run` and gets the result |
| **IF status == COMPLETED** | IF | Branches on `$json.status == "COMPLETED"` |
| **Success** | Set | Extracts feature name, test count, class name for downstream use |
| **Handle Error** | Set | Captures error message for logging or alerting |

---

## 5. API Reference

### POST /api/n8n/qa-agent/run

**Request body:**
```json
{
  "requirement": "User should be able to pay credit card bill",
  "useRag": true,
  "generateTestCases": true,
  "generateAutomationCode": true,
  "writeToFramework": false,
  "runTests": false,
  "callbackUrl": ""
}
```

| Field | Type | Required | Description |
|---|---|---|---|
| `requirement` | string | yes | Plain-English feature description |
| `useRag` | boolean | no | Enrich prompt with RAG context from Knowledge Base |
| `generateTestCases` | boolean | no | Generate test cases using AI |
| `generateAutomationCode` | boolean | no | Generate Java RestAssured/TestNG code |
| `writeToFramework` | boolean | no | Write generated code to `api-automation` project |
| `runTests` | boolean | no | Run `mvn clean test` (requires writeToFramework=true) |
| `callbackUrl` | string | no | Optional HTTP endpoint to POST the result to |

**Response:**
```json
{
  "workflowId": "550e8400-e29b-41d4-a716-446655440000",
  "status": "COMPLETED",
  "summary": "Pipeline completed — 2 step(s) passed.",
  "requirement": "User should be able to pay credit card bill",
  "useRag": true,
  "steps": [
    {
      "name": "RAG_SEARCH",
      "status": "COMPLETED",
      "summary": "Retrieved 3 context chunk(s) (412 chars)",
      "durationMs": 87
    },
    {
      "name": "GENERATE_TEST_CASES",
      "status": "COMPLETED",
      "summary": "Generated 8 test cases for feature 'Credit Card Bill'",
      "durationMs": 3241
    }
  ],
  "feature": "Credit Card Bill",
  "testCasesCount": 8,
  "generatedClassName": "CreditCardBillApiTest",
  "relativePath": "src/test/java/qa/test/CreditCardBillApiTest.java",
  "writtenFilePath": null,
  "executionStatus": null,
  "executionExitCode": null,
  "error": null
}
```

| Field | n8n Expression | Description |
|---|---|---|
| `workflowId` | `{{ $json.workflowId }}` | UUID for tracing this run |
| `status` | `{{ $json.status }}` | `COMPLETED`, `PARTIAL`, or `FAILED` |
| `summary` | `{{ $json.summary }}` | Human-readable result summary |
| `feature` | `{{ $json.feature }}` | Detected feature name |
| `testCasesCount` | `{{ $json.testCasesCount }}` | Number of generated test cases |
| `generatedClassName` | `{{ $json.generatedClassName }}` | Java class name |
| `relativePath` | `{{ $json.relativePath }}` | Path inside api-automation project |
| `writtenFilePath` | `{{ $json.writtenFilePath }}` | Set when writeToFramework=true |
| `executionStatus` | `{{ $json.executionStatus }}` | `PASSED` or `FAILED` (RUN_TESTS only) |
| `executionExitCode` | `{{ $json.executionExitCode }}` | Maven exit code (RUN_TESTS only) |
| `error` | `{{ $json.error.message }}` | Set only on validation/pipeline failures |

### GET /api/n8n/health

```json
{
  "status": "UP",
  "service": "qa-agent-backend",
  "n8nReady": true
}
```

---

## 6. Validation Errors

The endpoint always returns HTTP 200. Check `status` in your IF node:

```json
{
  "workflowId": "550e8400-e29b-41d4-a716-446655440000",
  "status": "FAILED",
  "summary": "Validation failed",
  "error": {
    "code": "INVALID_N8N_REQUEST",
    "message": "requirement must not be blank"
  }
}
```

**Possible validation error messages:**
- `requirement must not be blank`
- `At least one action must be selected (generateTestCases, generateAutomationCode, writeToFramework, or runTests).`
- `runTests requires writeToFramework to also be true (tests must be written to the framework before they can be run).`

---

## 7. curl Examples

### Health check
```bash
curl http://localhost:8080/api/n8n/health
```

### Generate test cases only
```bash
curl -s -X POST http://localhost:8080/api/n8n/qa-agent/run \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "User should be able to pay credit card bill",
    "useRag": false,
    "generateTestCases": true,
    "generateAutomationCode": false,
    "writeToFramework": false,
    "runTests": false
  }' | jq '{status, feature, testCasesCount}'
```

### Generate test cases + automation code
```bash
curl -s -X POST http://localhost:8080/api/n8n/qa-agent/run \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "User should be able to pay credit card bill",
    "useRag": true,
    "generateTestCases": true,
    "generateAutomationCode": true,
    "writeToFramework": false,
    "runTests": false
  }' | jq '{status, feature, testCasesCount, generatedClassName}'
```

### Generate + write to framework
```bash
curl -s -X POST http://localhost:8080/api/n8n/qa-agent/run \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "User should be able to pay credit card bill",
    "useRag": true,
    "generateTestCases": true,
    "generateAutomationCode": true,
    "writeToFramework": true,
    "runTests": false
  }' | jq '{status, writtenFilePath}'
```

### Full pipeline (generate + write + run tests)
```bash
curl -s -X POST http://localhost:8080/api/n8n/qa-agent/run \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "User should be able to pay credit card bill",
    "useRag": true,
    "generateTestCases": true,
    "generateAutomationCode": true,
    "writeToFramework": true,
    "runTests": true
  }' | jq '{status, executionStatus, executionExitCode}'
```

### With callback URL
```bash
curl -s -X POST http://localhost:8080/api/n8n/qa-agent/run \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "User should login with OTP",
    "useRag": true,
    "generateTestCases": true,
    "generateAutomationCode": true,
    "writeToFramework": false,
    "runTests": false,
    "callbackUrl": "http://localhost:5678/webhook/qa-result"
  }'
```

---

## 8. Difference from POST /api/agent/run

| Feature | `/api/agent/run` | `/api/n8n/qa-agent/run` |
|---|---|---|
| Input format | `actions: ["GENERATE_TEST_CASES", ...]` | Boolean flags |
| Response format | Nested objects | Flattened scalars |
| HTTP status on pipeline failure | 200 | 200 |
| workflowId field | No | Yes |
| Callback support | No | Yes |
| Designed for | Agent UI | n8n workflows |
