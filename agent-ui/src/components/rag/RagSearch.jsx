import { useState } from 'react';
import { searchRag } from '../../api/ragApi';

export default function RagSearch() {
  const [query, setQuery]           = useState('');
  const [maxResults, setMaxResults] = useState(5);
  const [loading, setLoading]       = useState(false);
  const [error, setError]           = useState('');
  const [results, setResults]       = useState(null);

  async function handleSearch() {
    if (!query.trim()) return;
    setLoading(true);
    setError('');
    setResults(null);
    try {
      const data = await searchRag(query.trim(), maxResults);
      setResults(data.results);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  return (
    <>
      <h2>Search Knowledge Base</h2>

      <div className="rag-search-form">
        <div className="input-group" style={{ flex: 1 }}>
          <label className="input-label">Query</label>
          <input
            className="input"
            placeholder="e.g. invalid card payment error codes"
            value={query}
            onChange={e => { setQuery(e.target.value); setError(''); setResults(null); }}
            onKeyDown={e => e.key === 'Enter' && handleSearch()}
            disabled={loading}
          />
        </div>
        <div className="input-group" style={{ width: '96px' }}>
          <label className="input-label">Max results</label>
          <input
            className="input"
            type="number"
            min={1}
            max={20}
            value={maxResults}
            onChange={e => setMaxResults(Number(e.target.value))}
            disabled={loading}
          />
        </div>
      </div>

      <div className="button-row">
        <button
          className="btn-primary"
          onClick={handleSearch}
          disabled={loading || !query.trim()}
        >
          {loading ? 'Searching…' : 'Search'}
        </button>
      </div>

      {error && <p className="error-box">{error}</p>}

      {results !== null && (
        results.length === 0
          ? <p className="info-box">No matching chunks found. Try a broader query.</p>
          : (
            <div className="search-results">
              <p className="hint">{results.length} result{results.length !== 1 ? 's' : ''} found</p>
              {results.map((r, i) => (
                <div key={i} className="search-result-card">
                  <div className="search-result-header">
                    <span className="search-result-doc">{r.documentName}</span>
                    <div style={{ display: 'flex', gap: '10px', alignItems: 'center' }}>
                      <span className="search-result-chunk">chunk {r.chunkIndex}</span>
                      <span className="search-result-score">score {r.score.toFixed(3)}</span>
                    </div>
                  </div>
                  <p className="search-result-content">{r.content}</p>
                </div>
              ))}
            </div>
          )
      )}
    </>
  );
}
