import { useState } from 'react';
import { scanFramework } from '../api/agentApi';

export default function FrameworkScanner() {
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  async function handleScan() {
    setLoading(true);
    setError(null);
    setResult(null);
    try {
      const data = await scanFramework();
      setResult(data);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  function handleClear() {
    setResult(null);
    setError(null);
  }

  return (
    <section className="card">
      <h2>1. Framework Scanner</h2>
      <p className="hint">Checks whether the configured automation framework directory is a valid Maven + TestNG project.</p>

      <div className="button-row">
        <button onClick={handleScan} disabled={loading} className="btn-primary">
          {loading ? 'Scanning…' : 'Scan Framework'}
        </button>
        {result || error ? (
          <button onClick={handleClear} className="btn-secondary">Clear</button>
        ) : null}
      </div>

      {error && <div className="error-box">{error}</div>}

      {result && (
        <div className="result-box">
          <div className={`status-badge ${result.valid ? 'badge-pass' : 'badge-fail'}`}>
            {result.valid ? 'Valid Framework' : 'Invalid Framework'}
          </div>

          <table className="info-table">
            <tbody>
              <BoolRow label="pom.xml found" value={result.pomFound} />
              <BoolRow label="src/main found" value={result.srcMainFound} />
              <BoolRow label="src/test found" value={result.srcTestFound} />
              <BoolRow label="TestNG found" value={result.testngFound} />
            </tbody>
          </table>

          {result.detectedTestPackages?.length > 0 && (
            <div className="package-list">
              <strong>Test Packages</strong>
              <ul>
                {result.detectedTestPackages.map((p) => <li key={p}>{p}</li>)}
              </ul>
            </div>
          )}

          {result.detectedFrameworkPackages?.length > 0 && (
            <div className="package-list">
              <strong>Framework Packages</strong>
              <ul>
                {result.detectedFrameworkPackages.map((p) => <li key={p}>{p}</li>)}
              </ul>
            </div>
          )}
        </div>
      )}
    </section>
  );
}

function BoolRow({ label, value }) {
  return (
    <tr>
      <td>{label}</td>
      <td className={value ? 'text-pass' : 'text-fail'}>{value ? '✓ Yes' : '✗ No'}</td>
    </tr>
  );
}
