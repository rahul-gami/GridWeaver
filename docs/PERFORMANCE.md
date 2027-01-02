# GridWeaver Performance and Load Audit

## Objective

The virtual-thread workload validates that the configured executor can process a bounded set of
simulated telemetry tasks while reporting concurrency, throughput and latency. It is a development
workload, not a production capacity or real-network benchmark.

## Recorded audit

The retained matrix was executed on Java 21 with 8 logical processors and a 2 GB maximum JVM heap.
The 1000 ms simulated I/O delay was used for all trials.

| Tasks | Status | Failed | Peak concurrent | Duration | Throughput | p95/p99 |
| ---: | --- | ---: | ---: | ---: | ---: | ---: |
| 10,000 | COMPLETED | 0 | 10,000 | 1140 ms | 8771.93/s | 1093.98 ms |
| 25,000 | COMPLETED | 0 | 25,000 | 1148 ms | 21777.00/s | 1051.90 ms |
| 50,000 | COMPLETED | 0 | 50,000 | 1138 ms | 43936.73/s | 1046.39 ms |

Raw results and host metadata are retained in:

- `docs/results/simulator-10000-tasks.json`
- `docs/results/simulator-25000-tasks.json`
- `docs/results/simulator-50000-tasks.json`
- `docs/results/load-audit-matrix.json`

## Execution model

- Java 21 virtual threads execute one task per simulated telemetry event.
- The simulator uses the same ingestion service and validation path as REST telemetry.
- The configured task count is bounded by application properties.
- Peak concurrency, throughput, latency percentiles and failure counts are reported.
- Tasks update the in-memory registry; they do not create real persistent devices or connections.

## Interpretation

- Throughput is completed tasks divided by workload duration.
- Latency includes the configured simulated delay and in-memory processing.
- Host CPU, memory, JVM settings and background load affect results.
- Results do not prove Kafka, WebSocket, real-network or production-scale capacity.
- Comparisons are meaningful only when workload configuration and host context are similar.
