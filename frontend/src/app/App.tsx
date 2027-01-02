import { useEffect, useMemo, useState } from 'react';
import { Client } from '@stomp/stompjs';
import { CircleMarker, MapContainer, Popup, TileLayer, useMap } from 'react-leaflet';
import type { LatLngBoundsExpression } from 'leaflet';

type DeviceState = 'IDLE' | 'CHARGING' | 'DISCHARGING' | 'FAULT';
type DeviceType = 'SOLAR' | 'BATTERY';
interface DeviceStatus {
  currentState: DeviceState;
  generationKw: number;
  consumptionKw: number;
  batteryPercent: number | null;
  temperatureC: number;
  lastTelemetryAt: string;
  stateVersion: number;
}
interface Device {
  device: { deviceId: string; deviceType: DeviceType; zoneId: string; latitude: number; longitude: number; enabled: boolean };
  status: DeviceStatus;
}
interface DeviceResponse { dataMode: string; total: number; timestamp: string; devices: Device[] }
interface DeviceUpdateResponse { devices: Device[]; timestamp: string }
interface TrendPoint { timestamp: number; generationKw: number; consumptionKw: number }
interface HeatmapZone { zoneId: string; latitude: number; longitude: number; generationKw: number; consumptionKw: number; intensityKw: number; level: 'LOW' | 'MEDIUM' | 'HIGH' }
interface BalancingDecision { sourceZoneId: string; targetZoneId: string; requestedKw: number; approvedKw: number; accepted: boolean; reason: string; decidedAt: string }
interface EventCenterEntry { id: string; timestamp: string; severity: string; zoneId: string; deviceId: string; eventType: string; previousState: string; resultingState: string; processingStatus: string; reason: string }

function createSeedTrend(): TrendPoint[] {
  const now = Date.now();
  const generation = fallbackDevices
    .filter((item) => item.device.deviceType === 'SOLAR')
    .reduce((sum, item) => sum + item.status.generationKw, 0);
  const consumption = fallbackDevices
    .reduce((sum, item) => sum + item.status.consumptionKw, 0);
  return Array.from({ length: 12 }, (_, index) => ({
    timestamp: now - (11 - index) * 300_000,
    generationKw: Number((generation * (0.94 + (index % 4) * 0.018)).toFixed(2)),
    consumptionKw: Number((consumption * (0.92 + ((index + 2) % 5) * 0.028)).toFixed(2)),
  }));
}

const fallbackDevices: Device[] = [
  ['solar-zone-a-001','SOLAR','zone-a',13.0185,77.5712,'IDLE',8.4,0.2,null,31.4],
  ['solar-zone-a-002','SOLAR','zone-a',13.0210,77.5805,'IDLE',7.9,0.2,null,30.8],
  ['solar-zone-a-003','SOLAR','zone-a',13.0142,77.5890,'IDLE',9.1,0.3,null,32.1],
  ['battery-zone-a-001','BATTERY','zone-a',13.0160,77.5750,'IDLE',0,1.2,78.5,28.4],
  ['battery-zone-a-002','BATTERY','zone-a',13.0195,77.5842,'CHARGING',0,3.8,64,29.7],
  ['battery-zone-a-003','BATTERY','zone-a',13.0128,77.5798,'CHARGING',0,4.1,52.5,30.2],
  ['solar-zone-b-001','SOLAR','zone-b',12.9762,77.5901,'IDLE',5.6,0.3,null,33],
  ['solar-zone-b-002','SOLAR','zone-b',12.9718,77.5994,'IDLE',6.2,0.2,null,32.5],
  ['solar-zone-b-003','SOLAR','zone-b',12.9680,77.5865,'IDLE',4.9,0.3,null,31.9],
  ['battery-zone-b-001','BATTERY','zone-b',12.9740,77.5945,'IDLE',0,1.5,71,29.1],
  ['battery-zone-b-002','BATTERY','zone-b',12.9702,77.6020,'DISCHARGING',3.2,0.4,68.5,31.5],
  ['battery-zone-b-003','BATTERY','zone-b',12.9665,77.5910,'IDLE',0,1.1,82,28],
  ['solar-zone-c-001','SOLAR','zone-c',12.9795,77.6380,'IDLE',4.5,0.4,null,34.2],
  ['solar-zone-c-002','SOLAR','zone-c',12.9735,77.6462,'IDLE',5.1,0.4,null,33.8],
  ['solar-zone-c-003','SOLAR','zone-c',12.9690,77.6325,'IDLE',3.8,0.3,null,33.1],
  ['battery-zone-c-001','BATTERY','zone-c',12.9768,77.6410,'DISCHARGING',4.8,0.5,59,32.4],
  ['battery-zone-c-002','BATTERY','zone-c',12.9712,77.6495,'DISCHARGING',4.2,0.5,46.5,33],
  ['battery-zone-c-003','BATTERY','zone-c',12.9678,77.6370,'FAULT',0,0.1,38,49.5],
  ['solar-zone-d-001','SOLAR','zone-d',12.9310,77.5840,'IDLE',6.8,0.2,null,30.4],
  ['solar-zone-d-002','SOLAR','zone-d',12.9265,77.5935,'IDLE',7.1,0.2,null,30.1],
  ['solar-zone-d-003','SOLAR','zone-d',12.9228,77.6015,'IDLE',6.4,0.2,null,29.8],
  ['battery-zone-d-001','BATTERY','zone-d',12.9290,77.5885,'CHARGING',0,3.4,73.5,28.9],
  ['battery-zone-d-002','BATTERY','zone-d',12.9248,77.5975,'IDLE',0,0.9,85,27.6],
  ['battery-zone-d-003','BATTERY','zone-d',12.9212,77.5912,'IDLE',0,1,76,28.2],
].map(([deviceId, deviceType, zoneId, latitude, longitude, state, generation, consumption, battery, temperature]) => ({
  device: { deviceId: String(deviceId), deviceType: deviceType as DeviceType, zoneId: String(zoneId), latitude: Number(latitude), longitude: Number(longitude), enabled: true },
  status: { currentState: state as DeviceState, generationKw: Number(generation), consumptionKw: Number(consumption), batteryPercent: battery === null ? null : Number(battery), temperatureC: Number(temperature), lastTelemetryAt: new Date().toISOString(), stateVersion: 1 },
}));

const stateColor: Record<DeviceState, string> = { IDLE: '#38bdf8', CHARGING: '#22c55e', DISCHARGING: '#f59e0b', FAULT: '#ef4444' };

function FitMap({ devices }: { devices: Device[] }) {
  const map = useMap();
  useEffect(() => {
    if (devices.length) map.fitBounds(devices.map((item) => [item.device.latitude, item.device.longitude] as [number, number]) as LatLngBoundsExpression, { padding: [34, 34], maxZoom: 14 });
  }, [devices, map]);
  return null;
}

function App() {
  const [devices, setDevices] = useState<Device[]>(fallbackDevices);
  const [source, setSource] = useState<'LOADING' | 'API' | 'DEMO'>('LOADING');
  const [connection, setConnection] = useState<'LOADING' | 'CONNECTED' | 'DEMO DATA'>('LOADING');
  const [apiError, setApiError] = useState<string | null>(null);
  const [retryVersion, setRetryVersion] = useState(0);
  const [filter, setFilter] = useState<'ALL' | DeviceType>('ALL');
  const [search, setSearch] = useState('');
  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [lastUpdated, setLastUpdated] = useState(new Date());
  const [trendHistory, setTrendHistory] = useState<TrendPoint[]>(createSeedTrend);
  const [trendWindow, setTrendWindow] = useState<12 | 24>(12);
  const [heatmapZones, setHeatmapZones] = useState<HeatmapZone[]>([]);
  const [balancingDecisions, setBalancingDecisions] = useState<BalancingDecision[]>([]);
  const [eventEntries, setEventEntries] = useState<EventCenterEntry[]>([]);
  const [eventSeverity, setEventSeverity] = useState('ALL');
  const [scenario, setScenario] = useState<'NORMAL' | 'PEAK LOAD' | 'FAULT RESPONSE'>('NORMAL');

  useEffect(() => {
    let alive = true;
    const load = async () => {
      try {
        const response = await fetch('/api/devices', { headers: { Accept: 'application/json' } });
        if (!response.ok) throw new Error(`API ${response.status}`);
        const payload = await response.json() as DeviceResponse;
        if (alive && Array.isArray(payload.devices)) {
          setDevices(payload.devices);
          setSource('API');
          setConnection('CONNECTED');
          setApiError(null);
          const timestamp = new Date(payload.timestamp);
          setLastUpdated(Number.isNaN(timestamp.getTime()) ? new Date() : timestamp);
        }
      } catch {
        if (alive) {
          setSource('DEMO');
          setConnection('DEMO DATA');
          setDevices(fallbackDevices);
          setApiError('Backend unavailable. Showing clearly labelled seeded preview data.');
        }
      }
    };
    void load();
    const timer = window.setInterval(() => { void load(); }, 10000);
    return () => { alive = false; window.clearInterval(timer); };
  }, [retryVersion]);

  useEffect(() => {
    const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const socketUrl = `${protocol}//${window.location.hostname}:8080/ws`;
    const client = new Client({
      brokerURL: socketUrl,
      reconnectDelay: 3000,
      onConnect: () => {
        setConnection('CONNECTED');
        setApiError(null);
        client.subscribe('/topic/devices', (message) => {
          const payload = JSON.parse(message.body) as DeviceUpdateResponse;
          if (Array.isArray(payload.devices)) {
            setDevices(payload.devices);
            setSource('API');
            const timestamp = new Date(payload.timestamp);
            setLastUpdated(Number.isNaN(timestamp.getTime()) ? new Date() : timestamp);
          }
        });
        client.subscribe('/topic/dashboard', (message) => {
          const payload = JSON.parse(message.body) as { timestamp: string };
          const timestamp = new Date(payload.timestamp);
          setLastUpdated(Number.isNaN(timestamp.getTime()) ? new Date() : timestamp);
        });
      },
      onStompError: () => {
        setConnection('LOADING');
      },
      onWebSocketClose: () => {
        setConnection((current) => current === 'CONNECTED' ? 'LOADING' : current);
      },
    });
    client.activate();
    return () => { void client.deactivate(); };
  }, []);

  useEffect(() => {
    let alive = true;
    const loadOperationalViews = async () => {
      try {
        const [heatmapResponse, balancingResponse, eventResponse] = await Promise.all([
          fetch('/api/dashboard/heatmap'),
          fetch('/api/balancing'),
          fetch(`/api/events/center?limit=100${eventSeverity === 'ALL' ? '' : `&severity=${encodeURIComponent(eventSeverity)}`}`),
        ]);
        if (!heatmapResponse.ok || !balancingResponse.ok || !eventResponse.ok) return;
        const heatmap = await heatmapResponse.json() as { zones: HeatmapZone[] };
        const balancing = await balancingResponse.json() as { decisions: BalancingDecision[] };
        const events = await eventResponse.json() as { events: EventCenterEntry[] };
        if (alive) {
          setHeatmapZones(heatmap.zones);
          setBalancingDecisions(balancing.decisions);
          setEventEntries(events.events);
        }
      } catch {
        // Existing REST fallback remains authoritative for the dashboard.
      }
    };
    void loadOperationalViews();
    const timer = window.setInterval(() => { void loadOperationalViews(); }, 15000);
    return () => { alive = false; window.clearInterval(timer); };
  }, [eventSeverity]);

  const visible = useMemo(() => devices.filter((item) => {
    const matchesType = filter === 'ALL' || item.device.deviceType === filter;
    const query = search.trim().toLowerCase();
    const matchesSearch = query.length === 0
      || item.device.deviceId.toLowerCase().includes(query)
      || item.device.zoneId.toLowerCase().includes(query);
    return matchesType && matchesSearch;
  }), [devices, filter, search]);
  const selected = devices.find((item) => item.device.deviceId === selectedId) ?? null;

  const counts = useMemo(() => ({
    solar: devices.filter((item) => item.device.deviceType === 'SOLAR').length,
    battery: devices.filter((item) => item.device.deviceType === 'BATTERY').length,
    faults: devices.filter((item) => item.status.currentState === 'FAULT').length,
    charging: devices.filter((item) => item.status.currentState === 'CHARGING').length,
    discharging: devices.filter((item) => item.status.currentState === 'DISCHARGING').length,
    generation: devices.filter((item) => item.device.deviceType === 'SOLAR').reduce((sum, item) => sum + item.status.generationKw, 0),
    consumption: devices.reduce((sum, item) => sum + item.status.consumptionKw, 0),
  }), [devices]);

  useEffect(() => {
    const timer = window.setTimeout(() => {
      setTrendHistory((current) => [
        ...current,
        { timestamp: Date.now(), generationKw: counts.generation, consumptionKw: counts.consumption },
      ].slice(-24));
    }, 250);
    return () => window.clearTimeout(timer);
  }, [counts.generation, counts.consumption]);

  return (
    <main className="gw-dashboard">
      <header className="topbar">
        <div className="brand"><div className="brand-mark">GW</div><div><strong>GRIDWEAVER</strong><span>MICROGRID OPERATIONS</span></div></div>
        <div className="topbar-right"><span className={`connection ${connection === 'CONNECTED' ? 'online' : connection === 'LOADING' ? 'loading' : ''}`}><i />{connection}</span><span className="sim-tag">SIMULATION ONLY</span></div>
      </header>
      {apiError && <div className="data-notice" role="alert"><span>{apiError}</span><button type="button" onClick={() => setRetryVersion((value) => value + 1)}>Retry connection</button></div>}
      <section className="page-heading"><div><div className="eyebrow">OPERATIONS / NETWORK OVERVIEW</div><h1>Microgrid Command Center</h1><p>Live device topology, battery state and regional generation telemetry.</p></div><div className="updated">LAST SYNC <b>{lastUpdated.toLocaleTimeString()}</b><span>{source === 'API' ? 'Backend registry' : 'Seeded preview data'}</span></div></section>
      <section className="metric-grid" aria-label="Network metrics">
        <Metric label="Registered devices" value={String(devices.length).padStart(2, '0')} note={`${counts.solar} solar · ${counts.battery} battery`} icon="◈" />
        <Metric label="Solar generation" value={`${counts.generation.toFixed(1)} kW`} note="Simulated aggregate output" icon="☀" />
        <Metric label="Consumption" value={`${counts.consumption.toFixed(1)} kW`} note="Simulated aggregate demand" icon="⌁" />
        <Metric label="Active alerts" value={String(counts.faults).padStart(2, '0')} note={`${counts.charging} charging · ${counts.discharging} discharging`} icon="△" alert={counts.faults > 0} />
      </section>
      <section className="analytics-grid" aria-label="Analytics trends">
        <div className="panel analytics-panel">
          <div className="panel-heading">
            <div><span className="eyebrow">ANALYTICS / ENERGY TREND</span><h2>Generation and consumption</h2></div>
            <div className="trend-actions" aria-label="Trend history window">
              {([12, 24] as const).map((windowSize) => (
                <button type="button" key={windowSize} className={trendWindow === windowSize ? 'active' : ''} onClick={() => setTrendWindow(windowSize)}>
                  {windowSize === 12 ? '12 pts' : '24 pts'}
                </button>
              ))}
            </div>
          </div>
          <div className="trend-chart-wrap">
            <TrendChart points={trendHistory.slice(-trendWindow)} />
          </div>
          <div className="trend-footer">
            <span><i className="generation-key"/>GENERATION <b>kW</b></span>
            <span><i className="consumption-key"/>CONSUMPTION <b>kW</b></span>
            <span className="trend-mode">{source === 'API' ? 'LIVE SESSION + BACKEND STATE' : 'SEEDED PREVIEW TREND'}</span>
          </div>
        </div>
      </section>
      <section className="operations-grid" aria-label="Regional operations">
        <div className="panel heatmap-panel">
          <div className="panel-heading">
            <div><span className="eyebrow">SIMULATED ENERGY HEATMAP</span><h2>Zone intensity</h2></div>
            <span className="heatmap-unit">kW · LIVE REGISTRY</span>
          </div>
          <div className="heatmap-grid">
            {heatmapZones.length === 0 ? <p className="empty-hint">Waiting for backend heatmap metrics.</p> :
              heatmapZones.map((zone) => (
                <div className={`heatmap-cell heat-${zone.level.toLowerCase()}`} key={zone.zoneId}>
                  <span>{zone.zoneId.toUpperCase()}</span>
                  <strong>{zone.intensityKw.toFixed(1)} kW</strong>
                  <small>{zone.generationKw.toFixed(1)} gen · {zone.consumptionKw.toFixed(1)} load</small>
                </div>
              ))}
          </div>
          <div className="heatmap-legend"><span><i className="heat-low"/>LOW</span><span><i className="heat-medium"/>MEDIUM</span><span><i className="heat-high"/>HIGH</span></div>
        </div>
        <div className="panel balancing-panel">
          <div className="panel-heading">
            <div><span className="eyebrow">REGIONAL BALANCING</span><h2>Transfer decisions</h2></div>
            <span className="heatmap-unit">DETERMINISTIC</span>
          </div>
          <div className="decision-list">
            {balancingDecisions.length === 0 ? <p className="empty-hint">No active surplus-to-deficit transfer required.</p> :
              balancingDecisions.slice(0, 4).map((decision) => (
                <div className="decision-row" key={`${decision.sourceZoneId}-${decision.targetZoneId}-${decision.decidedAt}`}>
                  <span className={decision.accepted ? 'decision-approved' : 'decision-rejected'}>{decision.accepted ? 'APPROVED' : 'REJECTED'}</span>
                  <b>{decision.sourceZoneId} → {decision.targetZoneId}</b>
                  <small>{decision.approvedKw.toFixed(1)} kW · {decision.reason}</small>
                </div>
              ))}
          </div>
        </div>
      </section>
      <section className="workspace-grid">
        <div className="map-panel">
          <div className="panel-heading"><div><span className="eyebrow">GEOSPATIAL VIEW</span><h2>Device network</h2></div><div className="map-actions"><span className="map-live"><i />{source === 'API' ? 'API SYNC' : 'PREVIEW'}</span><select aria-label="Filter devices" value={filter} onChange={(event) => setFilter(event.target.value as 'ALL' | DeviceType)}><option value="ALL">All devices</option><option value="SOLAR">Solar nodes</option><option value="BATTERY">Battery nodes</option></select></div></div>
          <div className="map-wrap"><MapContainer center={[12.973, 77.608]} zoom={12} scrollWheelZoom className="leaflet-map"><TileLayer attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>' url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"/><FitMap devices={visible}/>
            {visible.map((item) => <CircleMarker key={item.device.deviceId} center={[item.device.latitude, item.device.longitude]} radius={item.device.deviceType === 'BATTERY' ? 8 : 6} pathOptions={{ color: stateColor[item.status.currentState], fillColor: stateColor[item.status.currentState], fillOpacity: 0.82, weight: 2 }} eventHandlers={{ click: () => setSelectedId(item.device.deviceId) }}><Popup><strong>{item.device.deviceId}</strong><br/>{item.device.deviceType} · {item.status.currentState}<br/>{item.device.zoneId}</Popup></CircleMarker>)}
          </MapContainer><div className="map-scale">{devices.length} SIMULATED NODES · {new Set(devices.map((item) => item.device.zoneId)).size} ZONES</div></div>
          <div className="map-legend">{(['IDLE','CHARGING','DISCHARGING','FAULT'] as DeviceState[]).map((state) => <span key={state}><i style={{ background: stateColor[state] }}/>{state}</span>)}</div>
        </div>
        <aside className="side-column">
          <div className="panel zone-panel"><div className="panel-heading compact"><div><span className="eyebrow">REGIONAL DISTRIBUTION</span><h2>Grid zones</h2></div><span className="zone-count">04</span></div>
            {Array.from(new Set(devices.map((item) => item.device.zoneId))).sort().map((zone) => {
              const zoneDevices = devices.filter((item) => item.device.zoneId === zone);
              const total = zoneDevices.length;
              const faults = zoneDevices.filter((item) => item.status.currentState === 'FAULT').length;
              const coordinates = zoneDevices[0];
              return <button className={`zone-row ${selected?.device.zoneId === zone ? 'selected' : ''}`} key={zone} onClick={() => { const item = zoneDevices[0]; if (item) setSelectedId(item.device.deviceId); }}><span className="zone-dot"/><span className="zone-name">{zone.toUpperCase()}<small>{coordinates ? `${coordinates.device.latitude.toFixed(3)}°, ${coordinates.device.longitude.toFixed(3)}°` : 'No coordinates'}</small></span><b>{total} <small>NODES</small></b>{faults > 0 && <em>{faults} ALERT</em>}</button>;
            })}
          </div>
          <div className="panel detail-panel"><div className="panel-heading compact"><div><span className="eyebrow">DEVICE INSPECTOR</span><h2>{selected ? selected.device.deviceId : 'Select a node'}</h2></div><span className="inspector-icon">⌖</span></div>
            {selected ? <><div className="detail-state"><i style={{ background: stateColor[selected.status.currentState] }}/>{selected.status.currentState}<span>{selected.device.deviceType}</span></div><div className="detail-grid"><Detail label="Zone" value={selected.device.zoneId}/><Detail label="State version" value={`v${selected.status.stateVersion}`}/><Detail label="Generation" value={`${selected.status.generationKw.toFixed(1)} kW`}/><Detail label="Consumption" value={`${selected.status.consumptionKw.toFixed(1)} kW`}/><Detail label="Battery" value={selected.status.batteryPercent === null ? '—' : `${selected.status.batteryPercent.toFixed(1)}%`}/><Detail label="Temperature" value={`${selected.status.temperatureC.toFixed(1)} °C`}/></div></> : <p className="empty-hint">Choose any map marker or zone node to inspect its latest simulated telemetry.</p>}
          </div>
        </aside>
      </section>
      <section className="panel device-explorer" aria-label="Device Explorer">
        <div className="panel-heading">
          <div><span className="eyebrow">DEVICE EXPLORER</span><h2>Registered nodes</h2></div>
          <input className="device-search" type="search" value={search} onChange={(event) => setSearch(event.target.value)} placeholder="Search device or zone" aria-label="Search devices" />
        </div>
        <div className="device-table-wrap">
          <table className="device-table">
            <thead><tr><th>Device</th><th>Zone</th><th>Type</th><th>State</th><th>Generation</th><th>Consumption</th><th>Battery</th><th>Temperature</th></tr></thead>
            <tbody>
              {visible.map((item) => (
                <tr key={item.device.deviceId} className={selectedId === item.device.deviceId ? 'selected' : ''} onClick={() => setSelectedId(item.device.deviceId)}>
                  <td><strong>{item.device.deviceId}</strong></td><td>{item.device.zoneId}</td><td>{item.device.deviceType}</td>
                  <td><span className="state-pill"><i style={{ background: stateColor[item.status.currentState] }}/>{item.status.currentState}</span></td>
                  <td>{item.status.generationKw.toFixed(1)} kW</td><td>{item.status.consumptionKw.toFixed(1)} kW</td>
                  <td>{item.status.batteryPercent === null ? '—' : `${item.status.batteryPercent.toFixed(1)}%`}</td><td>{item.status.temperatureC.toFixed(1)} °C</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {visible.length === 0 && <p className="empty-hint">No devices match the current filters.</p>}
      </section>
      <section className="panel event-center" aria-label="Event Center">
        <div className="panel-heading">
          <div><span className="eyebrow">EVENT CENTER</span><h2>Processing and state events</h2></div>
          <div className="event-controls">
            <select aria-label="Scenario" value={scenario} onChange={(event) => {
              const selectedScenario = event.target.value as typeof scenario;
              setScenario(selectedScenario);
              setEventSeverity(selectedScenario === 'FAULT RESPONSE'
                ? 'CRITICAL'
                : selectedScenario === 'PEAK LOAD' ? 'WARNING' : 'ALL');
            }}>
              <option>NORMAL</option><option>PEAK LOAD</option><option>FAULT RESPONSE</option>
            </select>
            <select aria-label="Filter event severity" value={eventSeverity} onChange={(event) => setEventSeverity(event.target.value)}>
              <option>ALL</option><option>INFO</option><option>WARNING</option><option>CRITICAL</option>
            </select>
          </div>
        </div>
        <div className="event-table-wrap">
          <table className="event-table">
            <thead><tr><th>Time</th><th>Severity</th><th>Zone / device</th><th>Event</th><th>Transition</th><th>Status</th></tr></thead>
            <tbody>
              {eventEntries.map((entry) => (
                <tr key={entry.id}>
                  <td>{new Date(entry.timestamp).toLocaleTimeString()}</td>
                  <td><span className={`severity severity-${entry.severity.toLowerCase()}`}>{entry.severity}</span></td>
                  <td><strong>{entry.zoneId}</strong><small>{entry.deviceId}</small></td>
                  <td>{entry.eventType}</td>
                  <td>{entry.previousState} → {entry.resultingState}</td>
                  <td>{entry.processingStatus}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
        {eventEntries.length === 0 && <p className="empty-hint">No events match the selected severity. Battery decisions appear after telemetry processing.</p>}
      </section>
      <footer className="footer"><span>GRIDWEAVER STATE ENGINE <b>·</b> OPERATIONS DASHBOARD</span><span>NO REAL GRID CONTROL · {source === 'API' ? 'BACKEND AUTHORITATIVE' : 'LOCAL DEMO FALLBACK'}</span></footer>
    </main>
  );
}
function Metric({ label, value, note, icon, alert = false }: { label: string; value: string; note: string; icon: string; alert?: boolean }) { return <article className={`metric-card ${alert ? 'metric-alert' : ''}`}><div className="metric-top"><span>{label}</span><b>{icon}</b></div><strong>{value}</strong><small>{note}</small></article>; }
function Detail({ label, value }: { label: string; value: string }) { return <div className="detail-item"><span>{label}</span><b>{value}</b></div>; }
function TrendChart({ points }: { points: TrendPoint[] }) {
  const width = 900;
  const height = 190;
  const left = 52;
  const right = 18;
  const top = 16;
  const bottom = 28;
  const chartWidth = width - left - right;
  const chartHeight = height - top - bottom;
  const maximum = Math.max(
    1,
    ...points.flatMap((point) => [point.generationKw, point.consumptionKw]),
  );
  const ceiling = Math.ceil(maximum / 10) * 10;
  const x = (index: number) => points.length <= 1
    ? left + chartWidth / 2
    : left + (index / (points.length - 1)) * chartWidth;
  const y = (value: number) => top + chartHeight - (value / ceiling) * chartHeight;
  const generationPath = points.map((point, index) => `${index === 0 ? 'M' : 'L'} ${x(index)} ${y(point.generationKw)}`).join(' ');
  const consumptionPath = points.map((point, index) => `${index === 0 ? 'M' : 'L'} ${x(index)} ${y(point.consumptionKw)}`).join(' ');
  const latest = points.at(-1);

  return (
    <div className="trend-chart">
      <svg viewBox={`0 0 ${width} ${height}`} role="img" aria-label="Simulated generation and consumption trend in kilowatts">
        {[0, 0.25, 0.5, 0.75, 1].map((ratio) => {
          const lineY = top + chartHeight * ratio;
          const label = ceiling * (1 - ratio);
          return (
            <g key={ratio}>
              <line x1={left} x2={width - right} y1={lineY} y2={lineY} className="chart-grid-line" />
              <text x={left - 10} y={lineY + 4} textAnchor="end" className="chart-axis-label">{label.toFixed(0)}</text>
            </g>
          );
        })}
        {points.length > 0 && (
          <>
            <path d={generationPath} className="generation-line" />
            <path d={consumptionPath} className="consumption-line" />
            {points.map((point, index) => (
              <g key={point.timestamp}>
                <circle cx={x(index)} cy={y(point.generationKw)} r="2.5" className="generation-dot" />
                <circle cx={x(index)} cy={y(point.consumptionKw)} r="2.5" className="consumption-dot" />
              </g>
            ))}
          </>
        )}
        {points.length > 1 && (
          <>
            <text x={left} y={height - 7} className="chart-axis-label">{new Date(points[0].timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</text>
            <text x={width - right} y={height - 7} textAnchor="end" className="chart-axis-label">{new Date(points[points.length - 1].timestamp).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</text>
          </>
        )}
      </svg>
      {latest && (
        <div className="trend-values" aria-live="polite">
          <span><small>LATEST GENERATION</small><b>{latest.generationKw.toFixed(1)} kW</b></span>
          <span><small>LATEST CONSUMPTION</small><b>{latest.consumptionKw.toFixed(1)} kW</b></span>
        </div>
      )}
    </div>
  );
}
export default App;
