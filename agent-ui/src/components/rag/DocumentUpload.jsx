import { useState, useRef } from 'react';
import { ingestFile } from '../../api/ragApi';

const DOC_TYPES = [
  { value: '',              label: 'Select type (optional)' },
  { value: 'API_SPEC',      label: 'API Spec'               },
  { value: 'REQUIREMENT',   label: 'Requirement'            },
  { value: 'TEST_CASE',     label: 'Test Case'              },
  { value: 'FRAMEWORK_DOC', label: 'Framework Doc'          },
  { value: 'BUG_HISTORY',   label: 'Bug History'            },
  { value: 'OTHER',         label: 'Other'                  },
];

const ACCEPTED = '.txt,.md,.json,.yaml,.yml,.pdf,.docx';

export default function DocumentUpload({ onIngested }) {
  const [file, setFile]       = useState(null);
  const [docName, setDocName] = useState('');
  const [docType, setDocType] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError]     = useState('');
  const [success, setSuccess] = useState('');
  const fileInputRef = useRef(null);

  function handleFileChange(e) {
    const f = e.target.files?.[0];
    if (!f) return;
    setFile(f);
    setError('');
    setSuccess('');
    if (!docName.trim()) setDocName(f.name.replace(/\.[^.]+$/, ''));
  }

  function reset() {
    setFile(null);
    setDocName('');
    setDocType('');
    setError('');
    setSuccess('');
    if (fileInputRef.current) fileInputRef.current.value = '';
  }

  async function handleUpload() {
    if (!file)            { setError('Please select a file.'); return; }
    if (!docName.trim())  { setError('Document name is required.'); return; }
    setLoading(true);
    setError('');
    setSuccess('');
    try {
      const r = await ingestFile(file, docName.trim(), docType || undefined);
      setSuccess(`"${r.documentName}" ingested — ${r.chunksCreated} chunks stored.`);
      setFile(null);
      setDocName('');
      setDocType('');
      if (fileInputRef.current) fileInputRef.current.value = '';
      onIngested?.();
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  function fmtBytes(n) {
    if (n < 1024)        return `${n} B`;
    if (n < 1024 * 1024) return `${(n / 1024).toFixed(1)} KB`;
    return `${(n / (1024 * 1024)).toFixed(1)} MB`;
  }

  return (
    <>
      <input
        ref={fileInputRef}
        id="doc-upload-input"
        type="file"
        accept={ACCEPTED}
        style={{ display: 'none' }}
        onChange={handleFileChange}
        disabled={loading}
      />
      <label
        htmlFor="doc-upload-input"
        className={`file-upload-label${file ? ' has-file' : ''}`}
      >
        {file ? (
          <>
            <span className="file-upload-name">{file.name}</span>
            <span className="file-upload-size">{fmtBytes(file.size)}</span>
            <span className="file-upload-hint">Click to change</span>
          </>
        ) : (
          <>
            <span style={{ fontSize: '1.8rem', lineHeight: 1 }}>📄</span>
            <span style={{ fontWeight: 600, fontSize: '.88rem' }}>Click to choose a file</span>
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

      <div className="button-row">
        <button
          className="btn-primary"
          onClick={handleUpload}
          disabled={loading || !file || !docName.trim()}
        >
          {loading ? 'Uploading…' : 'Upload & Ingest'}
        </button>
        <button className="btn-secondary" onClick={reset} disabled={loading}>Clear</button>
      </div>

      {error   && <p className="error-box">{error}</p>}
      {success && <p className="success-box">{success}</p>}
    </>
  );
}
