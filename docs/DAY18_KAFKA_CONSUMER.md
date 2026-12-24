# GridWeaver — Day 18 Kafka Consumer

## Implemented

- Conditional Kafka consumer for `gridweaver.telemetry`
- Manual offset acknowledgement
- Duplicate event IDs acknowledged and ignored
- Older telemetry timestamps ignored by the Kafka ingestion path
- Consumer ingestion does not republish the event
- Two retries followed by dead-letter publishing
- Docker Compose topic initialization for `gridweaver.telemetry`

## Configuration

Kafka is disabled by default. Enable it with:

```bash
KAFKA_ENABLED=true ./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

The default consumer group is `gridweaver-telemetry-consumer`. Failed records are published to `gridweaver.telemetry.DLT` after the configured retries.

## Verification

- Backend Maven test suite: passes
- Backend package: passes
- Docker Compose configuration: passes
- Live Kafka consumer delivery: pending Docker runtime verification
