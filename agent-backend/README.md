# agent-backend

Spring Boot 3 service that orchestrates the QA agent pipeline.  
Runs on **port 8080** (Java 21 / Spring Boot 3.3.4).

---

## Quick start

```bash
# From the agent-backend directory
mvn spring-boot:run
```

Or build and run the jar:

```bash
mvn clean package
java -jar target/agent-backend-0.1.0-SNAPSHOT.jar
```

Health check:

```bash
curl http://localhost:8080/actuator/health
```

---

## Configuration

Edit `src/main/resources/application.yml`:

```yaml
automation:
  framework:
    path: /absolute/path/to/api-automation   # ← change this
```

---

## APIs

### 1. Generate test cases

**`POST /api/agent/test-cases/generate`**

Converts a plain-English requirement into a set of test cases covering
positive, negative, and edge scenarios.

```bash
curl -s -X POST http://localhost:8080/api/agent/test-cases/generate \
  -H "Content-Type: application/json" \
  -d '{
    "requirement": "User should login using mobile number and OTP"
  }' | jq .
```

Example response:

```json
{
  "feature": "User Login OTP",
  "testCases": [
    {
      "title": "Successful User Login OTP with valid inputs",
      "priority": "High",
      "type": "positive",
      "steps": ["User should login", "mobile number", "OTP"],
      "expectedResult": "API returns HTTP 200 and a success payload"
    },
    {
      "title": "User Login OTP fails with invalid inputs",
      "priority": "High",
      "type": "negative",
      "steps": ["Send a request with incorrect / malformed data", "Observe the response"],
      "expectedResult": "API returns HTTP 400 with a descriptive error message"
    }
  ]
}
```

---

### 2. Generate automation code

**`POST /api/agent/automation-code/generate`**

Takes the output of step 1 (feature + testCases) and returns a ready-to-compile
Java RestAssured + TestNG test class as a source-code string.

```bash
curl -s -X POST http://localhost:8080/api/agent/automation-code/generate \
  -H "Content-Type: application/json" \
  -d '{
    "feature": "OTP Login",
    "testCases": [
      {
        "title": "Login with valid OTP",
        "priority": "High",
        "type": "positive",
        "steps": ["Enter mobile number", "Enter valid OTP"],
        "expectedResult": "User should login successfully"
      },
      {
        "title": "Login fails with wrong OTP",
        "priority": "High",
        "type": "negative",
        "steps": ["Enter mobile number", "Enter incorrect OTP"],
        "expectedResult": "API returns HTTP 400 with error message"
      }
    ]
  }' | jq .
```

Example response:

```json
{
  "className":    "OtpLoginApiTest",
  "relativePath": "src/test/java/qa/test/OtpLoginApiTest.java",
  "code":         "package qa.test;\n\nimport io.restassured.RestAssured;\n..."
}
```

---

### 3. Scan framework

**`GET /api/agent/framework/scan`**

Inspects the directory at `automation.framework.path` and reports whether
it looks like a valid Maven + TestNG project.

```bash
curl -s http://localhost:8080/api/agent/framework/scan | jq .
```

Example response:

```json
{
  "valid":                    true,
  "pomFound":                 true,
  "srcMainFound":             true,
  "srcTestFound":             true,
  "testngFound":              true,
  "detectedTestPackages":     ["qa.test", "qa.test.json"],
  "detectedFrameworkPackages":["qa.api", "qa.utils", "qa.helpers"]
}
```

---

### 4. Write test to framework

**`POST /api/agent/framework/write-test`**

Writes the generated Java source file into the api-automation project.  
Pass the response body from step 2 directly as the request body here.

```bash
curl -s -X POST http://localhost:8080/api/agent/framework/write-test \
  -H "Content-Type: application/json" \
  -d '{
    "className":    "OtpLoginApiTest",
    "relativePath": "src/test/java/qa/test/OtpLoginApiTest.java",
    "code":         "package qa.test;\n\npublic class OtpLoginApiTest {}"
  }'
```

Returns **204 No Content** on success. The file is now on disk at:  
`<automation.framework.path>/src/test/java/qa/test/OtpLoginApiTest.java`

If the file already existed, a backup is created at:  
`<automation.framework.path>/src/test/java/qa/test/OtpLoginApiTest.java.bak`

**Path traversal is rejected:**

```bash
# This will return 403 Forbidden
curl -s -X POST http://localhost:8080/api/agent/framework/write-test \
  -H "Content-Type: application/json" \
  -d '{
    "className":    "Evil",
    "relativePath": "../../etc/passwd",
    "code":         "hacked"
  }' | jq .
```

---

### 5. Run tests

**`POST /api/agent/framework/run-tests`**

Executes `mvn clean test` inside the framework directory and streams the output.  
This call is **synchronous** – it waits for Maven to finish before responding.

```bash
curl -s -X POST http://localhost:8080/api/agent/framework/run-tests | jq .
```

Example response (passing):

```json
{
  "status":   "PASSED",
  "exitCode": 0,
  "logs":     "[INFO] Scanning for projects...\n...\n[INFO] BUILD SUCCESS\n"
}
```

Example response (failing):

```json
{
  "status":   "FAILED",
  "exitCode": 1,
  "logs":     "[INFO] Scanning for projects...\n...\n[ERROR] Tests run: 3, Failures: 1\n"
}
```

---

## End-to-end flow

Run all five steps in sequence to go from a requirement to executed tests:

```bash
BASE=http://localhost:8080

# 1 – Generate test cases
TC=$(curl -s -X POST $BASE/api/agent/test-cases/generate \
  -H "Content-Type: application/json" \
  -d '{"requirement": "User should login using mobile number and OTP"}')
echo $TC | jq .

# 2 – Generate automation code (pipe step-1 output directly)
CODE=$(echo $TC | curl -s -X POST $BASE/api/agent/automation-code/generate \
  -H "Content-Type: application/json" \
  -d @-)
echo $CODE | jq .

# 3 – Scan framework (optional readiness check)
curl -s $BASE/api/agent/framework/scan | jq .

# 4 – Write the generated file into the framework
echo $CODE | curl -s -X POST $BASE/api/agent/framework/write-test \
  -H "Content-Type: application/json" \
  -d @-

# 5 – Run the tests
curl -s -X POST $BASE/api/agent/framework/run-tests | jq .
```

---

## Package structure

```
src/main/java/com/qaagent/backend/
├── AgentBackendApplication.java   ← Spring Boot entry point
├── controller/
│   ├── AgentController.java       ← /test-cases and /automation-code endpoints
│   └── FrameworkController.java   ← /framework/* endpoints
├── service/
│   ├── TestCaseGeneratorService.java       ← mocked test-case generation logic
│   ├── AutomationCodeGeneratorService.java ← Java code template builder
│   └── FrameworkService.java               ← scan / write / run Maven
├── dto/
│   ├── TestCase.java
│   ├── GenerateTestCasesRequest.java
│   ├── GenerateTestCasesResponse.java
│   ├── GenerateAutomationCodeRequest.java
│   ├── GenerateAutomationCodeResponse.java
│   ├── WriteTestRequest.java
│   ├── FrameworkScanResponse.java
│   ├── RunTestsResponse.java
│   └── ErrorResponse.java
├── config/
│   └── AutomationFrameworkConfig.java  ← binds automation.framework.path
├── exception/
│   ├── AgentException.java
│   ├── PathTraversalException.java
│   └── GlobalExceptionHandler.java
└── util/
    └── PathValidator.java  ← prevents path traversal attacks
```

---

## Replacing mocks with a real LLM

- **Test case generation** → replace `TestCaseGeneratorService.generate()` with an LLM API call.
- **Code generation** → replace `AutomationCodeGeneratorService.generateCode()` with an LLM API call.

The controllers, DTOs, and framework-integration code remain unchanged.
