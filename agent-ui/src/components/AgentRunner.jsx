import { useState } from 'react';
import { runAgent } from '../api/agentApi';

const ACTION_CHAIN = [
  { id: 'GENERATE_TEST_CASES',      label: 'Generate Test Cases'      },
  { id: 'GENERATE_AUTOMATION_CODE', label: 'Generate Automation Code'  },
  { id: 'WRITE_TO_FRAMEWORK',       label: 'Write to Framework'        },
  { id: 'RUN_TESTS',                label: 'Run Tests'                 },
];

const STATUS_META = {
  COMPLETED:   { dot: 'dot-completed', label: 'Completed'  },
  FAILED:      { dot: 'dot-failed',    label: 'Failed'     },
  SKIPPED:     { dot: 'dot-skipped',   label: 'Skipped'    },
  IN_PROGRESS: { dot: 'dot-running',   label: 'Running…'   },
  PENDING:     { dot: 'dot-pending',   label: 'Pending'    },
};

export default function AgentRunner() {
  const [requirement, setRequirement]     = useState('');
  const [selectedActions, setActions]     = useState(['GENERATE_TEST_CASES']);
  const [useRag, setUseRag]               = useState(true);

  const [loading, setLoading]             = useState(false);
  const [error, setError]                 = useState('');
  const [result, setResult]               = useState(null);

  const [expandedTc, setExpandedTc]       = useState(null);
  const [copied, setCopied]               = useState(false);

  // ── action checkbox with cascade logic ──────────────────────────────
  function toggleAction(id) {
    const idx = ACTION_CHAIN.findIndex(a => a.id === id);
    setActions(prev => {
      if (prev.includes(id)) {
        // Uncheck this and everything downstream
        return prev.filter(a => ACTION_CHAIN.findIndex(x => x.id === a) < idx);
      } else {
        // Check this and everything upstream
        return ACTION_CHAIN.slice(0, idx + 1).map(a => a.id);
      }
    });
  }

  // ── run ─────────────────────────────────────────────────────────────
  async function handleRun() {
    if (!requirement.trim()) { setError('Requirement is required.'); return; }
    setLoading(true);
    setError('');
    setResult(null);
    setExpandedTc(null);
    try {
      const data = await runAgent({
        requirement: requirement.trim(),
        actions: selectedActions,
        useRag,
      });
      setResult(data);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  // ── helpers ──────────────────────────────────────────────────────────
  function durationLabel(step) {
    if (!step.startedAt || !step.completedAt) return null;
    const ms = new Date(step.completedAt) - new Date(step.startedAt);
    return ms < 1000 ? `${ms}ms` : `${(ms / 1000).toFixed(1)}s`;
  }

  function copyCode() {
    navigator.clipboard.writeText(result.automationCode.code);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  }

  // ── render ──────────────────────────────────────────────────────────
  return (
    <div className="card">
      <h2>Agent Runner</h2>
      <p className="hint">
        Run the full QA pipeline with one click. The agent coordinates RAG context
        retrieval, test case generation, automation code generation, and optionally
        writing and running tests — returning full step-level visibility.
      </p>

      {/* Requirement */}
      <div className="input-group">
        <label className="input-label">Requirement</label>
        <textarea
          className="textarea"
          rows={3}
          placeholder="e.g. User should be able to pay credit card bill via net banking"
          value={requirement}
          onChange={e => { setRequirement(e.target.value); setError(''); }}
          disabled={loading}
        />
      </div>

      {/* Pipeline steps checkboxes */}
      <div className="input-group">
        <label className="input-label">Pipeline Steps</label>
        <div className="action-chain">
          {ACTION_CHAIN.map((action, idx) => {
            const checked = selectedActions.includes(action.id);
            return (
              <label key={action.id} className={`action-item${checked ? ' checked' : ''}`}>
                <input
                  type="checkbox"
                  checked={checked}
                  onChange={() => toggleAction(action.id)}
                  disabled={loading}
                />
                <span className="action-num">{idx + 1}</span>
                <span className="action-label">{action.label}</span>
              </label>
            );
          })}
        </div>
        <p className="hint" style={{ marginTop: 6 }}>
          Steps are chained — selecting a later step auto-selects all prerequisites.
        </p>
      </div>

      {/* RAG toggle */}
      <label className="rag-toggle-row">
        <input
          type="checkbox"
          checked={useRag}
          onChange={e => setUseRag(e.target.checked)}
          disabled={loading}
        />
        <span>Use RAG context from Knowledge Base</span>
        <span className="rag-toggle-hint">enriches test generation with your ingested docs</span>
      </label>

      {/* Run button */}
      <div className="button-row" style={{ marginTop: 16 }}>
        <button
          className="btn-primary btn-run"
          onClick={handleRun}
          disabled={loading || !requirement.trim() || selectedActions.length === 0}
        >
          {loading ? 'Running pipeline…' : 'Run Agent'}
        </button>
      </div>

      {loading && (
        <p className="info-box" style={{ marginTop: 10 }}>
          Pipeline is running — this may take 20–60 seconds depending on the AI provider.
        </p>
      )}

      {error && <p className="error-box">{error}</p>}

      {/* ── Results ────────────────────────────────────────────── */}
      {result && (
        <div className="agent-result">

          {/* Status + next action */}
          <div className="agent-result-banner">
            <span className={`agent-overall-status status-${result.status.toLowerCase()}`}>
              {result.status}
            </span>
            {result.nextSuggestedAction && (
              <span className="agent-next-hint">{result.nextSuggestedAction}</span>
            )}
          </div>

          {/* Step list */}
          <div className="step-result-list">
            {result.steps.map((step, i) => {
              const meta = STATUS_META[step.status] ?? STATUS_META.PENDING;
              const dur  = durationLabel(step);
              const text = step.errorMessage ?? step.summary;
              return (
                <div key={i} className={`step-result-row ${step.status.toLowerCase()}`}>
                  <div className="step-result-left">
                    <span className={`step-dot ${meta.dot}`} />
                    <span className="step-result-name">
                      {step.name.replace(/_/g, ' ')}
                    </span>
                  </div>
                  <div className="step-result-right">
                    {text && <span className="step-result-summary">{text}</span>}
                    {dur  && <span className="step-result-timing">{dur}</span>}
                  </div>
                </div>
              );
            })}
          </div>

          {/* Test cases */}
          {result.testCases?.testCases?.length > 0 && (
            <div className="agent-output-section">
              <div className="agent-output-header">
                <span className="agent-output-title">Test Cases</span>
                <span className="agent-output-badge">
                  {result.testCases.testCases.length} · {result.testCases.feature}
                </span>
              </div>
              <div className="tc-accordion">
                {result.testCases.testCases.map((tc, i) => (
                  <div key={i} className={`tca-item type-${tc.type}`}>
                    <button
                      className="tca-header"
                      onClick={() => setExpandedTc(expandedTc === i ? null : i)}
                    >
                      <div className="tca-left">
                        <span className={`badge badge-type-${tc.type}`}>{tc.type}</span>
                        <span className="tca-title">{tc.title}</span>
                      </div>
                      <div className="tca-right">
                        <span className="badge">{tc.priority}</span>
                        <span className="tca-chevron">{expandedTc === i ? '▲' : '▼'}</span>
                      </div>
                    </button>
                    {expandedTc === i && (
                      <div className="tca-body">
                        <ol>
                          {tc.steps.map((s, j) => <li key={j}>{s}</li>)}
                        </ol>
                        <p className="tca-expected">
                          <strong>Expected:</strong> {tc.expectedResult}
                        </p>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            </div>
          )}

          {/* Automation code */}
          {result.automationCode?.code && (
            <div className="agent-output-section">
              <div className="agent-output-header">
                <span className="agent-output-title">Automation Code</span>
                <span className="agent-output-badge">{result.automationCode.className}</span>
              </div>
              <p className="hint" style={{ marginBottom: 6 }}>
                {result.automationCode.relativePath}
              </p>
              <div className="code-block-wrapper">
                <button className="btn-copy" onClick={copyCode}>
                  {copied ? 'Copied!' : 'Copy'}
                </button>
                <pre className="code-block">{result.automationCode.code}</pre>
              </div>
            </div>
          )}

        </div>
      )}
    </div>
  );
}
