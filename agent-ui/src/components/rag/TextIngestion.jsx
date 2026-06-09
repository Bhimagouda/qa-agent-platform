import { useState } from 'react';
import { ingestText } from '../../api/ragApi';

const DOC_TYPES = [
  { value: '',              label: 'Select type (optional)' },
  { value: 'API_SPEC',      label: 'API Spec'               },
  { value: 'REQUIREMENT',   label: 'Requirement'            },
  { value: 'TEST_CASE',     label: 'Test Case'              },
  { value: 'FRAMEWORK_DOC', label: 'Framework Doc'          },
  { value: 'BUG_HISTORY',   label: 'Bug History'            },
  { value: 'OTHER',         label: 'Other'                  },
];

export default function TextIngestion({ onIngested }) {
  const [docName, setDocName] = useState('');
  const [docType, setDocType] = useState('');
  const [content, setContent] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError]     = useState('');
  const [success, setSuccess] = useState('');

  function reset() {
    setDocName(''); setDocType(''); setContent(''); setError(''); setSuccess('');
  }

  async function handleSubmit() {
    if (!docName.trim()) { setError('Document name is required.'); return; }
    if (!content.trim()) { setError('Content is required.'); return; }
    setLoading(true);
    setError('');
    setSuccess('');
    try {
      const r = await ingestText(docName.trim(), docType || undefined, content.trim());
      setSuccess(`"${r.documentName}" ingested — ${r.chunksCreated} chunks stored.`);
      reset();
      onIngested?.();
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  return (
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
        <label className="input-label">Document Type</label>
        <select className="input" value={docType} onChange={e => setDocType(e.target.value)} disabled={loading}>
          {DOC_TYPES.map(t => <option key={t.value} value={t.value}>{t.label}</option>)}
        </select>
      </div>

      <div className="input-group">
        <label className="input-label">Content</label>
        <textarea
          className="textarea"
          rows={8}
          placeholder="Paste API documentation, OpenAPI spec, or requirement notes..."
          value={content}
          onChange={e => { setContent(e.target.value); setError(''); }}
          disabled={loading}
        />
      </div>

      <div className="button-row">
        <button
          className="btn-primary"
          onClick={handleSubmit}
          disabled={loading || !docName.trim() || !content.trim()}
        >
          {loading ? 'Ingesting…' : 'Ingest Document'}
        </button>
        <button className="btn-secondary" onClick={reset} disabled={loading}>Clear</button>
      </div>

      {error   && <p className="error-box">{error}</p>}
      {success && <p className="success-box">{success}</p>}
    </>
  );
}
