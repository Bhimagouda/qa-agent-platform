import { useState } from 'react';
import { runTests } from '../api/agentApi';

export default function TestExecutionPanel() {
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  async function handleRun() {
    setLoading(true);
    setError(null);
    setResult(null);
    try {
      const data = await runTests();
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
      <h2>5. Run Tests</h2>
      <p className="hint">Executes <code>mvn clean test</code> inside the framework. This is synchronous and may take a while.</p>

      <div className="button-row">
        <button onClick={handleRun} disabled={loading} className="btn-primary">
          {loading ? 'Running Maven…' : 'Run Maven Tests'}
        </button>
        {(result || error) && (
          <button onClick={handleClear} className="btn-secondary">Clear</button>
        )}
      </div>

      {loading && (
        <div className="info-box">Running tests… this may take several minutes. Please wait.</div>
      )}

      {error && <div className="error-box">{error}</div>}

      {result && (
        <div className="result-box">
          <div className={`status-badge ${result.status === 'PASSED' ? 'badge-pass' : 'badge-fail'}`}>
            {result.status}
          </div>

          <table className="info-table">
            <tbody>
              <tr>
                <td>Exit Code</td>
                <td><code>{result.exitCode}</code></td>
              </tr>
            </tbody>
          </table>

          {result.logs && (
            <div className="log-section">
              <strong>Maven Output</strong>
              <pre className="log-block">{result.logs}</pre>
            </div>
          )}
        </div>
      )}
    </section>
  );
}
