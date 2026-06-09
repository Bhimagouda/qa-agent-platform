import { useState } from 'react';
import { generateTestCases } from '../api/agentApi';

export default function RequirementInput({ onTestCasesGenerated }) {
  const [requirement, setRequirement] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState(null);

  async function handleGenerate() {
    if (!requirement.trim()) {
      setError('Please enter a business requirement.');
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const data = await generateTestCases(requirement.trim());
      onTestCasesGenerated(data);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  function handleClear() {
    setRequirement('');
    setError(null);
    onTestCasesGenerated(null);
  }

  return (
    <section className="card">
      <h2>2. Requirement Input</h2>
      <p className="hint">Describe the business requirement and the agent will generate test cases.</p>

      <textarea
        className="textarea"
        rows={5}
        placeholder="e.g. User should be able to login using mobile number and OTP…"
        value={requirement}
        onChange={(e) => setRequirement(e.target.value)}
        disabled={loading}
      />

      <div className="button-row">
        <button onClick={handleGenerate} disabled={loading || !requirement.trim()} className="btn-primary">
          {loading ? 'Generating…' : 'Generate Test Cases'}
        </button>
        <button onClick={handleClear} className="btn-secondary" disabled={loading}>
          Clear
        </button>
      </div>

      {error && <div className="error-box">{error}</div>}
    </section>
  );
}
