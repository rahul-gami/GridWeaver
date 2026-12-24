package com.gridweaver.messaging;

import com.gridweaver.ingestion.StaleTelemetryException;
import com.gridweaver.ingestion.TelemetryIngestionRequest;
import com.gridweaver.ingestion.TelemetryIngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.DltHandler;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        prefix = "gridweaver.messaging.kafka",
        name = "enabled",
        havingValue = "true"
)
public class TelemetryKafkaConsumer {

    private static final Logger LOG = LoggerFactory.getLogger(TelemetryKafkaConsumer.class);

    private final TelemetryIngestionService ingestionService;

    public TelemetryKafkaConsumer(TelemetryIngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @KafkaListener(
            topics = "${gridweaver.messaging.kafka.topic:gridweaver.telemetry}",
            groupId = "gridweaver-telemetry-consumer"
    )
    public void consume(TelemetryIngestionRequest telemetry, Acknowledgment acknowledgment) {
        try {
            var response = ingestionService.ingestFromKafka(telemetry);
            LOG.info("Kafka telemetry applied: eventId={}, deviceId={}, status={}",
                    response.eventId(), response.deviceId(), response.processingStatus());
        } catch (IllegalStateException duplicate) {
            LOG.warn("Kafka telemetry duplicate ignored: {}", duplicate.getMessage());
        } catch (StaleTelemetryException stale) {
            LOG.warn("Kafka telemetry out-of-order event ignored: {}", stale.getMessage());
        } finally {
            acknowledgment.acknowledge();
        }
    }

    @DltHandler
    public void handleDeadLetter(TelemetryIngestionRequest telemetry) {
        LOG.error("Kafka telemetry moved to dead-letter topic: eventId={}, deviceId={}",
                telemetry.eventId(), telemetry.deviceId());
    }
}
