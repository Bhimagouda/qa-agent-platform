package com.qaagent.backend.rag.dto;

import java.util.List;

/**
 * Response body for GET /api/rag/documents
 *
 * Example:
 * {
 *   "documents": [
 *     {
 *       "documentName": "swagger",
 *       "documentType": "API_SPEC",
 *       "fileName": "swagger.json",
 *       "chunks": 12,
 *       "createdAt": "2024-01-15T10:30:00Z"
 *     }
 *   ]
 * }
 */
public record DocumentListResponse(List<DocumentInfo> documents) {}
