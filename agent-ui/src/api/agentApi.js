const BASE_URL = 'http://localhost:8090';

async function handleResponse(res) {
  if (res.status === 204) return null;
  const data = await res.json();
  if (!res.ok) {
    const msg = data?.message || data?.error || `HTTP ${res.status}`;
    throw new Error(msg);
  }
  return data;
}

export async function scanFramework() {
  const res = await fetch(`${BASE_URL}/api/agent/framework/scan`);
  return handleResponse(res);
}

export async function generateTestCases(requirement) {
  const res = await fetch(`${BASE_URL}/api/agent/test-cases/generate`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ requirement }),
  });
  return handleResponse(res);
}

export async function generateAutomationCode(feature, testCases) {
  const res = await fetch(`${BASE_URL}/api/agent/automation-code/generate`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ feature, testCases }),
  });
  return handleResponse(res);
}

export async function writeTestFile(className, relativePath, code) {
  const res = await fetch(`${BASE_URL}/api/agent/framework/write-test`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ className, relativePath, code }),
  });
  return handleResponse(res);
}

export async function runTests() {
  const res = await fetch(`${BASE_URL}/api/agent/framework/run-tests`, {
    method: 'POST',
  });
  return handleResponse(res);
}

export async function runAgent({ requirement, actions, useRag = true, writeToFramework = false, runTests = false }) {
  const res = await fetch(`${BASE_URL}/api/agent/run`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ requirement, actions, useRag, writeToFramework, runTests }),
  });
  return handleResponse(res);
}

export async function ingestDocument(documentName, content) {
  const res = await fetch(`${BASE_URL}/api/rag/ingest-text`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ documentName, content }),
  });
  return handleResponse(res);
}

export async function ingestFile(file, documentName, documentType) {
  const form = new FormData();
  form.append('file', file);
  form.append('documentName', documentName);
  if (documentType) form.append('documentType', documentType);
  const res = await fetch(`${BASE_URL}/api/rag/ingest-file`, {
    method: 'POST',
    body: form,
  });
  return handleResponse(res);
}

export async function searchRag(query, maxResults = 5) {
  const res = await fetch(`${BASE_URL}/api/rag/search`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ query, maxResults }),
  });
  return handleResponse(res);
}
