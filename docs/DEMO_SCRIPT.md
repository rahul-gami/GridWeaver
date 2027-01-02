# GridWeaver Demo Script

## 1. Start the system

1. Start the backend on Java 21:
   `cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=local`
2. Start the frontend: `cd frontend && npm run dev`
3. Open the Vite URL, normally `http://localhost:5173`.

## 2. Demonstrate authority and live state

- Show the 24 seeded simulated devices and four zones.
- Filter/search the Device Explorer.
- Select a map marker and inspect its authoritative telemetry.
- Explain the visible simulation-only label and demo fallback behavior.

## 3. Demonstrate analytics

- Switch between 12-point and 24-point trend windows.
- Show generation, consumption and kW units.
- Open the heatmap and explain LOW/MEDIUM/HIGH thresholds.

## 4. Demonstrate state and balancing

- Use the Event Center to inspect battery decisions.
- Filter by severity.
- Show the regional balancing decision panel and the deterministic transfer limit.
- Explain that transfer decisions are advisory simulated calculations, not physical control.

## 5. Demonstrate virtual threads

- Start a bounded workload through `/api/simulator/start`.
- Poll `/api/simulator/status`.
- Show completed/failed counts, peak concurrent tasks and latency metrics.

## 6. Optional Kafka

If Docker and Kafka are available:

```bash
docker compose -f infra/docker-compose.yml up -d
cd backend
KAFKA_ENABLED=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

Verify the broker, topic creation and telemetry topic activity before claiming live delivery.
