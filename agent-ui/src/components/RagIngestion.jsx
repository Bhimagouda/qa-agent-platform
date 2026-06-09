import { useState, useRef } from 'react';
import { ingestDocument, ingestFile, searchRag } from '../api/agentApi';

const DOC_TYPES = [
  { value: '',              label: 'Auto-detect'   },
  { value: 'API_SPEC',      label: 'API Spec'       },
  { value: 'REQUIREMENT',   label: 'Requirement'    },
  { value: 'TEST_CASE',     label: 'Test Case'      },
  { value: 'FRAMEWORK_DOC', label: 'Framework Doc'  },
  { value: 'BUG_HISTORY',   label: 'Bug History'    },
  { value: 'OTHER',         label: 'Other'          },
];

const ACCEPTED = '.txt,.md,.json,.yaml,.yml,.pdf,.docx';

export default function RagIngestion({ onDocumentIngested }) {
  const [tab, setTab] = useState('text');

  // Text tab
  const [docName, setDocName] = useState('');
  const [content, setContent] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError]     = useState('');

  // File tab
  const [file, setFile]               = useState(null);
  const [fileDocName, setFileDocName] = useState('');
  const [fileDocType, setFileDocType] = useState('');
  const [fileLoading, setFileLoading] = useState(false);
  const [fileError, setFileError]     = useState('');
  const fileInputRef = useRef(null);

  // Shared
  const [ingestedDocs, setIngestedDocs] = useState([]);

  // Search
  const [searchQuery, setSearchQuery]     = useState('');
  const [searching, setSearching]         = useState(false);
  const [searchResults, setSearchResults] = useState(null);
  const [searchError, setSearchError]     = useState('');

  function addIngested(name, chunks) {
    setIngestedDocs(prev => [{ name, chunks, id: Date.now() }, ...prev]);
    onDocumentIngested?.();
  }

  async function handleIngestText() {
    if (!docName.trim()) { setError('Document name is required.'); return; }
    if (!content.trim()) { setError('Content is required.'); return; }
    setLoading(true);
    setError('');
    try {
      const r = await ingestDocument(docName.trim(), content.trim());
      addIngested(r.documentName, r.chunksCreated);
      setDocName('');
      setContent('');
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  async function handleIngestFile() {
    if (!file)                { setFileError('Please select a file.'); return; }
    if (!fileDocName.trim())  { setFileError('Document name is required.'); return; }
    setFileLoading(true);
    setFileError('');
    try {
      const r = await ingestFile(file, fileDocName.trim(), fileDocType || undefined);
      addIngested(r.documentName, r.chunksCreated);
      resetFileForm();
    } catch (e) {
      setFileError(e.message);
    } finally {
      setFileLoading(false);
    }
  }

  function handleFileChange(e) {
    const f = e.target.files?.[0];
    if (!f) return;
    setFile(f);
    setFileError('');
    if (!fileDocName.trim()) {
      setFileDocName(f.name.replace(/\.[^.]+$/, ''));
    }
  }

  function resetFileForm() {
    setFile(null);
    setFileDocName('');
    setFileDocType('');
    setFileError('');
    if (fileInputRef.current) fileInputRef.current.value = '';
  }

  function formatBytes(n) {
    if (n < 1024)        return `${n} B`;
    if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`;
    return `${(n / (1024 * 1024)).toFixed(1)} MB`;
  }

  async function handleSearch() {
    if (!searchQuery.trim()) return;
    setSearching(true);
    setSearchError('');
    setSearchResults(null);
    try {
      const data = await searchRag(searchQuery.trim(), 3);
      setSearchResults(data.results);
    } catch (e) {
      setSearchError(e.message);
    } finally {
      setSearching(false);
    }
  }

  return (
    <div className="card">
      <h2>RAG Knowledge Base</h2>
      <p className="hint">
        Ingest your API docs or requirement notes so the AI references real
        endpoints and error codes when generating test cases.
      </p>

      {/* ── Tab switcher ── */}
      <div className="rag-tabs">
        <button
          className={`rag-tab${tab === 'text' ? ' active' : ''}`}
          onClick={() => setTab('text')}
        >
          Paste Text
        </button>
        <button
          className={`rag-tab${tab === 'file' ? ' active' : ''}`}
          onClick={() => setTab('file')}
        >
          Upload File
        </button>
      </div>

      {/* ── Paste text ── */}
      {tab === 'text' && (
        <>
          <div className="input-group">
            <label className="input-label">Document Name</label>
            <input
              className="input"
              placeholder="e.g. payment-api-doc"
              value={docName}
              onChange={e => { setDocName(e.target.value); setError(''); }}
              disabled={loading}
            />
          </div>

          <div className="input-group">
            <label className="input-label">Document Content</label>
            <textarea
              className="textarea"
              rows={6}
              placeholder="Paste API documentation, OpenAPI spec, or requirement notes here..."
              value={content}
              onChange={e => { setContent(e.target.value); setError(''); }}
              disabled={loading}
            />
          </div>

          <div className="button-row">
            <button
              className="btn-primary"
              onClick={handleIngestText}
              disabled={loading || !docName.trim() || !content.trim()}
            >
              {loading ? 'Ingesting…' : 'Ingest Document'}
            </button>
            <button
              className="btn-secondary"
              onClick={() => { setDocName(''); setContent(''); setError(''); }}
              disabled={loading}
            >
              Clear
            </button>
          </div>

          {error && <p className="error-box">{error}</p>}
        </>
      )}

      {/* ── Upload file ── */}
      {tab === 'file' && (
        <>
          <input
            ref={fileInputRef}
            id="rag-file-input"
            type="file"
            accept={ACCEPTED}
            style={{ display: 'none' }}
            onChange={handleFileChange}
            disabled={fileLoading}
          />
          <label
            htmlFor="rag-file-input"
            className={`file-upload-label${file ? ' has-file' : ''}`}
          >
            {file ? (
              <>
                <span className="file-upload-name">{file.name}</span>
                <span className="file-upload-size">{formatBytes(file.size)}</span>
                <span className="file-upload-hint">Click to change file</span>
              </>
            ) : (
              <>
                <span style={{ fontSize: '1.8rem', lineHeight: 1 }}>📄</span>
                <span style={{ fontWeight: 600, fontSize: '.88rem' }}>
                  Click to choose a file
                </span>
                <span className="file-upload-hint">
                  .txt · .md · .json · .yaml · .yml · .pdf · .docx — max 10 MB
                </span>
              </>
            )}
          </label>

          <div className="input-group">
            <label className="input-label">Document Name</label>
            <input
              className="input"
              placeholder="e.g. payment-swagger"
              value={fileDocName}
              onChange={e => { setFileDocName(e.target.value); setFileError(''); }}
              disabled={fileLoading}
            />
          </div>

          <div className="input-group">
            <label className="input-label">
              Document Type{' '}
              <span style={{ color: 'var(--gray-400)', fontWeight: 400 }}>
                (optional)
              </span>
            </label>
            <select
              className="input"
              value={fileDocType}
              onChange={e => setFileDocType(e.target.value)}
              disabled={fileLoading}
            >
              {DOC_TYPES.map(t => (
                <option key={t.value} value={t.value}>{t.label}</option>
              ))}
            </select>
          </div>

          <div className="button-row">
            <button
              className="btn-primary"
              onClick={handleIngestFile}
              disabled={fileLoading || !file || !fileDocName.trim()}
            >
              {fileLoading ? 'Uploading…' : 'Upload & Ingest'}
            </button>
            <button
              className="btn-secondary"
              onClick={resetFileForm}
              disabled={fileLoading}
            >
              Clear
            </button>
          </div>

          {fileError && <p className="error-box">{fileError}</p>}
        </>
      )}

      {/* ── Ingested docs (both tabs) ── */}
      {ingestedDocs.length > 0 && (
        <div className="rag-doc-list">
          <span className="rag-doc-list-title">
            Ingested this session ({ingestedDocs.length})
          </span>
          <div className="rag-doc-chips">
            {ingestedDocs.map(doc => (
              <span key={doc.id} className="rag-doc-chip">
                <span className="rag-doc-chip-name">{doc.name}</span>
                <span className="rag-doc-chip-count">{doc.chunks} chunks</span>
              </span>
            ))}
          </div>
        </div>
      )}

      {/* ── Search (shown after any ingest) ── */}
      {ingestedDocs.length > 0 && (
        <div className="rag-search-section">
          <h3>Verify — search ingested docs</h3>
          <div className="rag-search-row">
            <input
              className="input"
              placeholder="e.g. payment error codes"
              value={searchQuery}
              onChange={e => {
                setSearchQuery(e.target.value);
                setSearchResults(null);
                setSearchError('');
              }}
              onKeyDown={e => e.key === 'Enter' && handleSearch()}
              disabled={searching}
            />
            <button
              className="btn-secondary"
              onClick={handleSearch}
              disabled={searching || !searchQuery.trim()}
            >
              {searching ? 'Searching…' : 'Search'}
            </button>
          </div>

          {searchError && <p className="error-box">{searchError}</p>}

          {searchResults && (
            searchResults.length === 0
              ? <p className="info-box">No matching chunks found. Try a different query.</p>
              : (
                <div className="rag-search-results">
                  {searchResults.map((r, i) => (
                    <div key={i} className="rag-result-card">
                      <div className="rag-result-meta">
                        <span className="rag-result-doc">{r.documentName}</span>
                        <span className="rag-result-score">score {r.score.toFixed(3)}</span>
                      </div>
                      <p className="rag-result-content">{r.content}</p>
                    </div>
                  ))}
                </div>
              )
          )}
        </div>
      )}
    </div>
  );
}
