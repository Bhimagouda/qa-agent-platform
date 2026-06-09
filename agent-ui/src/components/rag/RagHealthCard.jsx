import { useState, useEffect } from 'react';
import { getRagHealth } from '../../api/ragApi';

export default function RagHealthCard() {
  const [health, setHealth]   = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError]     = useState('');

  async function load() {
    setLoading(true);
    setError('');
    try {
      setHealth(await getRagHealth());
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { load(); }, []);

  return (
    <div className="card">
      <div className="rag-health-header">
        <h2>Store Health</h2>
        <button className="btn-secondary btn-sm" onClick={load} disabled={loading}>
          {loading ? '…' : 'Refresh'}
        </button>
      </div>

      {error && <p className="error-box">{error}</p>}

      {health && (
        <div className="rag-health-grid">
          <div className="rag-health-item">
            <span className="rag-health-label">Status</span>
            <span className={`rag-health-value ${health.healthy ? 'text-pass' : 'text-fail'}`}>
              {health.healthy ? 'Healthy' : 'Unhealthy'}
            </span>
          </div>
          <div className="rag-health-item">
            <span className="rag-health-label">Store</span>
            <span className="rag-health-value">{health.storeType}</span>
          </div>
          <div className="rag-health-item">
            <span className="rag-health-label">Collection</span>
            <span className="rag-health-value">{health.collectionName}</span>
          </div>
          <div className="rag-health-item">
            <span className="rag-health-label">Total Chunks</span>
            <span className="rag-health-value">{health.documentsCount}</span>
          </div>
        </div>
      )}
    </div>
  );
}
