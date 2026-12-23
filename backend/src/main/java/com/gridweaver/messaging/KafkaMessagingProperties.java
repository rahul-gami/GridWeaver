package com.gridweaver.messaging;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "gridweaver.messaging.kafka")
public record KafkaMessagingProperties(
        boolean enabled,
        @NotBlank String topic
) {
}
