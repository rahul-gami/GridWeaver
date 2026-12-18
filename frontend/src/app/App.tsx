import L from 'leaflet';

/**
 * Workspace placeholder view for GridWeaver (live map arrives in the Day 13 frontend phase).
 * Live map, device telemetry, and WebSocket streams will connect in scheduled phases.
 */
function App() {
  return (
    <main className="gw-shell">
      <section className="gw-card" aria-labelledby="gw-workspace-title">
        <span className="gw-badge">SIMULATED ENVIRONMENT · WORKSPACE</span>
        <h1 id="gw-workspace-title" className="gw-title">
          GridWeaver Microgrid Command Center
        </h1>
        <p className="gw-subtitle">
          Frontend workspace initialized with React, TypeScript, Vite, and Leaflet ({L.version}).
          Backend telemetry, Kafka event pipelines, and GIS map views are scheduled in subsequent
          milestones.
        </p>

        <div className="gw-grid">
          <div className="gw-panel">
            <div className="gw-panel-label">Runtime Stack</div>
            <div className="gw-panel-value">React 19 + TS + Leaflet</div>
          </div>
          <div className="gw-panel">
            <div className="gw-panel-label">Telemetry Source</div>
            <div className="gw-panel-value">Pending Backend Phase</div>
          </div>
          <div className="gw-panel">
            <div className="gw-panel-label">Control Scope</div>
            <div className="gw-panel-value">Simulation Only</div>
          </div>
        </div>
      </section>
    </main>
  );
}

export default App;
