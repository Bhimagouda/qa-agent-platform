import { useState } from 'react';
import FrameworkScanner from './components/FrameworkScanner';
import AgentRunner from './components/AgentRunner';
import RagDashboard from './components/rag/RagDashboard';
import './App.css';

export default function App() {
  const [page, setPage]       = useState('agent');
  const [agentKey, setAgentKey] = useState(0);

  function handleReset() {
    setAgentKey(k => k + 1);
  }

  return (
    <div className="app">
      <header className="app-header">
        <div className="header-content">
          <div>
            <h1>QA Agent Platform</h1>
            <p>AI-powered test generation and automation pipeline</p>
          </div>
          {page === 'agent' && (
            <button onClick={handleReset} className="btn-reset">Reset All</button>
          )}
        </div>
      </header>

      <nav className="app-nav">
        <div className="app-nav-inner">
          <button
            className={`app-nav-tab${page === 'agent' ? ' active' : ''}`}
            onClick={() => setPage('agent')}
          >
            Agent Flow
          </button>
          <button
            className={`app-nav-tab${page === 'knowledge' ? ' active' : ''}`}
            onClick={() => setPage('knowledge')}
          >
            Knowledge Base
          </button>
        </div>
      </nav>

      <main className="app-main">
        {page === 'agent' ? (
          <>
            <FrameworkScanner />
            <AgentRunner key={agentKey} />
          </>
        ) : (
          <RagDashboard />
        )}
      </main>

      <footer className="app-footer">
        Backend: <code>http://localhost:8080</code>
      </footer>
    </div>
  );
}
