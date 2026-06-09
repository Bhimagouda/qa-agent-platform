import { useState } from 'react';
import { generateAutomationCode, writeTestFile } from '../api/agentApi';

export default function AutomationCodeViewer({ testCasesData, onCodeGenerated }) {
  const [codeData, setCodeData] = useState(null);
  const [loading, setLoading] = useState(false);
  const [writing, setWriting] = useState(false);
  const [writeStatus, setWriteStatus] = useState(null);
  const [error, setError] = useState(null);
  const [copied, setCopied] = useState(false);

  async function handleGenerate() {
    if (!testCasesData) return;
    setLoading(true);
    setError(null);
    setWriteStatus(null);
    setCodeData(null);
    try {
      const data = await generateAutomationCode(testCasesData.feature, testCasesData.testCases);
      setCodeData(data);
      onCodeGenerated(data);
    } catch (e) {
      setError(e.message);
    } finally {
      setLoading(false);
    }
  }

  async function handleWrite() {
    if (!codeData) return;
    setWriting(true);
    setWriteStatus(null);
    setError(null);
    try {
      await writeTestFile(codeData.className, codeData.relativePath, codeData.code);
      setWriteStatus('success');
    } catch (e) {
      setWriteStatus('error');
      setError(e.message);
    } finally {
      setWriting(false);
    }
  }

  async function handleCopy() {
    if (!codeData?.code) return;
    await navigator.clipboard.writeText(codeData.code);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  }

  function handleClear() {
    setCodeData(null);
    setWriteStatus(null);
    setError(null);
    onCodeGenerated(null);
  }

  return (
    <section className="card">
      <h2>3. Automation Code Generator</h2>
      <p className="hint">Generates a Java RestAssured test class from the test cases above.</p>

      <div className="button-row">
        <button
          onClick={handleGenerate}
          disabled={loading || !testCasesData}
          className="btn-primary"
        >
          {loading ? 'Generating…' : 'Generate Automation Code'}
        </button>
        {codeData && (
          <button onClick={handleClear} className="btn-secondary">Clear</button>
        )}
      </div>

      {error && <div className="error-box">{error}</div>}

      {codeData && (
        <>
          <div className="code-meta">
            <span>Class: <strong>{codeData.className}</strong></span>
            <span>Path: <code>{codeData.relativePath}</code></span>
          </div>

          <div className="code-block-wrapper">
            <button onClick={handleCopy} className="btn-copy">
              {copied ? 'Copied!' : 'Copy Code'}
            </button>
            <pre className="code-block"><code>{codeData.code}</code></pre>
          </div>

          <div className="write-section">
            <h3>4. Write Test File</h3>
            <p className="hint">
              Writes the generated class to <code>{codeData.relativePath}</code> inside the automation framework.
            </p>
            <div className="button-row">
              <button onClick={handleWrite} disabled={writing} className="btn-primary">
                {writing ? 'Writing…' : 'Write Test to Framework'}
              </button>
            </div>
            {writeStatus === 'success' && (
              <div className="success-box">Test file written successfully to <code>{codeData.relativePath}</code></div>
            )}
            {writeStatus === 'error' && (
              <div className="error-box">{error}</div>
            )}
          </div>
        </>
      )}
    </section>
  );
}
