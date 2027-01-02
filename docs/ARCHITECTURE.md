# GridWeaver Architecture

## Runtime layers

1. **React dashboard:** GIS map, KPIs, analytics, heatmap, regional balancing, Event Center and
   Device Explorer. REST polling reconciles data while STOMP receives device updates.
2. **Spring Boot API:** validates telemetry, owns authoritative device state and exposes dashboard
   and operational contracts.
3. **Domain services:** device registry, battery state machine, telemetry guard policy, simulator,
   balancing engine and bounded audit journals.
4. **Messaging:** Spring for Apache Kafka publishes versioned telemetry and consumes it with
   duplicate/stale handling and dead-letter/error configuration.
5. **Infrastructure:** Docker Compose provides a local Apache Kafka KRaft broker.

## Request flow

Telemetry arrives over REST or Kafka, is validated against registered device metadata, updates the
thread-safe in-memory registry, evaluates battery transition rules, records audit decisions and
publishes a dashboard update. Kafka failures do not roll back already-applied authoritative state.

## State and persistence boundary

The current development deployment uses process-local device state, deduplication and audit journals.
It is intentionally deterministic and restartable. Kafka is an integration boundary, not a database.
Production deployment should add durable storage and explicit retention policies.

## Concurrency

Java 21 virtual threads execute simulator tasks. The registry uses concurrent maps and atomic
snapshot updates. State-machine evaluation is factory-based and isolated per evaluation.

## Simulation boundary

GridWeaver models fictional devices and operational scenarios only. It never connects to or controls
physical electrical infrastructure.
