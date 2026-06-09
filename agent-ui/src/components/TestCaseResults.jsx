export default function TestCaseResults({ data, onGenerateCode }) {
  if (!data) return null;

  const { feature, testCases } = data;

  return (
    <section className="card">
      <h2>Generated Test Cases</h2>
      <p className="feature-label">Feature: <strong>{feature}</strong></p>

      <div className="test-case-grid">
        {testCases.map((tc, i) => (
          <div key={i} className={`test-case-card type-${tc.type}`}>
            <div className="tc-header">
              <span className="tc-title">{tc.title}</span>
              <div className="tc-badges">
                <span className="badge">{tc.priority}</span>
                <span className={`badge badge-type-${tc.type}`}>{tc.type}</span>
              </div>
            </div>
            <div className="tc-body">
              <strong>Steps</strong>
              <ol>
                {tc.steps.map((s, j) => <li key={j}>{s}</li>)}
              </ol>
              <strong>Expected Result</strong>
              <p>{tc.expectedResult}</p>
            </div>
          </div>
        ))}
      </div>

      <div className="button-row">
        <button onClick={() => onGenerateCode(data)} className="btn-primary">
          Generate Automation Code →
        </button>
      </div>
    </section>
  );
}
