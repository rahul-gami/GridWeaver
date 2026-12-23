package com.gridweaver.messaging;

import com.gridweaver.ingestion.TelemetryIngestionRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import org.springframework.stereotype.Component;

import java.util.concurrent.CompletableFuture;

@Component
@ConditionalOnProperty(
        prefix = "gridweaver.messaging.kafka",
        name = "enabled",
        havingValue = "true"
)
public class TelemetryKafkaPublisher {

    private static final Logger LOG = LoggerFactory.getLogger(TelemetryKafkaPublisher.class);

    private final KafkaTemplate<String, TelemetryIngestionRequest> kafkaTemplate;
    private final KafkaMessagingProperties properties;

    public TelemetryKafkaPublisher(
            KafkaTemplate<String, TelemetryIngestionRequest> kafkaTemplate,
            KafkaMessagingProperties properties
    ) {
        this.kafkaTemplate = kafkaTemplate;
        this.properties = properties;
    }

    public void publish(TelemetryIngestionRequest telemetry) {
        CompletableFuture<SendResult<String, TelemetryIngestionRequest>> future =
                kafkaTemplate.send(properties.topic(), telemetry.deviceId(), telemetry);
        future.whenComplete((result, error) -> {
            if (error != null) {
                LOG.error("Kafka telemetry publish failed: eventId={}, topic={}",
                        telemetry.eventId(), properties.topic(), error);
                return;
            }
            if (result != null) {
                LOG.debug("Kafka telemetry published: eventId={}, topic={}, partition={}, offset={}",
                        telemetry.eventId(),
                        result.getRecordMetadata().topic(),
                        result.getRecordMetadata().partition(),
                        result.getRecordMetadata().offset());
            }
        });
    }

    public String topic() {
        return properties.topic();
    }
}
