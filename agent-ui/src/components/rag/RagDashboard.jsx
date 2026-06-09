import { useState } from 'react';
import RagHealthCard from './RagHealthCard';
import DocumentUpload from './DocumentUpload';
import TextIngestion from './TextIngestion';
import DocumentList from './DocumentList';
import RagSearch from './RagSearch';

export default function RagDashboard() {
  const [ingestTab, setIngestTab]       = useState('file');
  const [refreshTrigger, setRefreshTrigger] = useState(0);

  function handleIngested() {
    setRefreshTrigger(n => n + 1);
  }

  return (
    <div className="rag-dashboard">

      <RagHealthCard />

      {/* ── Add to knowledge base ── */}
      <div className="card">
        <h2>Add to Knowledge Base</h2>
        <p className="hint">
          Ingest API docs, OpenAPI specs, requirement notes, or test data so the
          AI can reference real endpoints and error codes when generating test cases.
        </p>

        <div className="rag-tabs">
          <button
            className={`rag-tab${ingestTab === 'file' ? ' active' : ''}`}
            onClick={() => setIngestTab('file')}
          >
            Upload File
          </button>
          <button
            className={`rag-tab${ingestTab === 'text' ? ' active' : ''}`}
            onClick={() => setIngestTab('text')}
          >
            Paste Text
          </button>
        </div>

        {ingestTab === 'file'
          ? <DocumentUpload onIngested={handleIngested} />
          : <TextIngestion  onIngested={handleIngested} />
        }
      </div>

      {/* ── Ingested documents ── */}
      <div className="card">
        <DocumentList refreshTrigger={refreshTrigger} />
      </div>

      {/* ── Search ── */}
      <div className="card">
        <RagSearch />
      </div>

    </div>
  );
}
