import { useState, useEffect, useCallback } from 'react';
import { listDocuments, deleteDocument } from '../../api/ragApi';

export default function DocumentList({ refreshTrigger }) {
  const [docs, setDocs]           = useState([]);
  const [loading, setLoading]     = useState(true);
  const [error, setError]         = useState('');
  const [deleting, setDeleting]   = useState(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await listDocuments();
      setDocs(data.documents ?? []);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => { load(); }, [load, refreshTrigger]);

  async function handleDelete(name) {
    if (!window.confirm(`Delete "${name}" and all its chunks from the knowledge base?`)) return;
    setDeleting(name);
    try {
      await deleteDocument(name);
      setDocs(prev => prev.filter(d => d.documentName !== name));
    } catch (e) {
      setError(e.message);
    } finally {
      setDeleting(null);
    }
  }

  function fmtDate(iso) {
    if (!iso) return '—';
    try { return new Date(iso).toLocaleString(); } catch { return iso; }
  }

  return (
    <>
      <div className="rag-panel-header">
        <h2>Documents ({docs.length})</h2>
        <button className="btn-secondary btn-sm" onClick={load} disabled={loading}>
          {loading ? '…' : 'Refresh'}
        </button>
      </div>

      {error && <p className="error-box">{error}</p>}

      {loading && <p className="hint">Loading…</p>}

      {!loading && docs.length === 0 && (
        <p className="info-box">No documents ingested yet. Upload a file or paste text above.</p>
      )}

      {docs.length > 0 && (
        <div className="doc-list">
          {docs.map(doc => (
            <div key={doc.documentName} className="doc-list-item">
              <div className="doc-list-main">
                <span className="doc-list-name">{doc.documentName}</span>
                <div className="doc-list-meta">
                  {doc.documentType && (
                    <span className="doc-type-badge">{doc.documentType}</span>
                  )}
                  {doc.fileName && (
                    <span className="doc-meta-text">{doc.fileName}</span>
                  )}
                  <span className="doc-meta-text">{doc.chunks} chunks</span>
                  <span className="doc-meta-text">{fmtDate(doc.createdAt)}</span>
                </div>
              </div>
              <button
                className="btn-delete"
                onClick={() => handleDelete(doc.documentName)}
                disabled={deleting === doc.documentName}
                title={`Delete ${doc.documentName}`}
              >
                {deleting === doc.documentName ? '…' : 'Delete'}
              </button>
            </div>
          ))}
        </div>
      )}
    </>
  );
}
