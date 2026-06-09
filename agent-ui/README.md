# agent-ui

React + Vite dashboard for the QA Agent Platform. Provides a step-by-step UI to drive the full test-generation pipeline against `agent-backend`.

## Prerequisites

- Node.js 20+
- `agent-backend` running on `http://localhost:8080`

## Setup

```bash
npm install
npm run dev
```

The dev server starts at `http://localhost:5173`. All `/api/*` requests are proxied to `http://localhost:8080` (configured in `vite.config.js`).

## Build for production

```bash
npm run build
npm run preview   # preview the production build locally
```

## Backend URL

The API base URL is set in `src/api/agentApi.js`:

```js
const BASE_URL = 'http://localhost:8080';
```

Change this value if your backend runs on a different host or port.

## Pipeline

| Step | Section | Endpoint |
|------|---------|----------|
| 1 | Framework Scanner | `GET /api/agent/framework/scan` |
| 2 | Requirement Input | `POST /api/agent/test-cases/generate` |
| 3 | Automation Code Generator | `POST /api/agent/automation-code/generate` |
| 4 | Write Test File | `POST /api/agent/framework/write-test` |
| 5 | Run Tests | `POST /api/agent/framework/run-tests` |

## Project structure

```
src/
├── api/
│   └── agentApi.js              # All fetch calls to agent-backend
├── components/
│   ├── FrameworkScanner.jsx     # Step 1 — scan framework directory
│   ├── RequirementInput.jsx     # Step 2 — enter business requirement
│   ├── TestCaseResults.jsx      # Display generated test cases as cards
│   ├── AutomationCodeViewer.jsx # Step 3+4 — generate & write Java test class
│   └── TestExecutionPanel.jsx   # Step 5 — run Maven tests, show logs
├── App.jsx                      # Root layout, shared state, pipeline indicator
├── App.css                      # All styles (no UI library)
└── main.jsx                     # React entry point
```
