const BASE_URL = 'http://localhost:8080';

async function handleResponse(res) {
  if (res.status === 204) return null;
  const data = await res.json();
  if (!res.ok) {
    const msg = data?.message || data?.error || `HTTP ${res.status}`;
    throw new Error(msg);
  }
  return data;
}

export async function getRagHealth() {
  const res = await fetch(`${BASE_URL}/api/rag/health`);
  return handleResponse(res);
}

export async function listDocuments() {
  const res = await fetch(`${BASE_URL}/api/rag/documents`);
  return handleResponse(res);
}

export async function deleteDocument(documentName) {
  const res = await fetch(
    `${BASE_URL}/api/rag/documents/${encodeURIComponent(documentName)}`,
    { method: 'DELETE' }
  );
  return handleResponse(res);
}

export async function ingestText(documentName, documentType, content) {
  const res = await fetch(`${BASE_URL}/api/rag/ingest-text`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ documentName, content, documentType }),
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
