package com.gridweaver.common;

import com.gridweaver.config.GridWeaverProperties;
import com.gridweaver.simulator.SimulatorService;
import com.gridweaver.messaging.TelemetryKafkaPublisher;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Exposes application health and component readiness for the GridWeaver dashboard.
 */
@RestController
@RequestMapping("/api")
public class HealthController {

    private final ObjectProvider<HealthEndpoint> healthEndpointProvider;
    private final GridWeaverProperties properties;
    private final Environment environment;
    private final Clock clock;
    private final ObjectProvider<SimulatorService> simulatorServiceProvider;
    private final ObjectProvider<TelemetryKafkaPublisher> kafkaPublisherProvider;

    public HealthController(
            ObjectProvider<HealthEndpoint> healthEndpointProvider,
            GridWeaverProperties properties,
            Environment environment,
            Clock clock,
            ObjectProvider<SimulatorService> simulatorServiceProvider,
            ObjectProvider<TelemetryKafkaPublisher> kafkaPublisherProvider
    ) {
        this.healthEndpointProvider = healthEndpointProvider;
        this.properties = properties;
        this.environment = environment;
        this.clock = clock;
        this.simulatorServiceProvider = simulatorServiceProvider;
        this.kafkaPublisherProvider = kafkaPublisherProvider;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        HealthEndpoint healthEndpoint = healthEndpointProvider.getIfAvailable();
        String overallStatus = healthEndpoint != null
                ? healthEndpoint.health().getStatus().getCode()
                : "UP";

        String serviceName = environment.getProperty("spring.application.name", "gridweaver-backend");
        boolean virtualThreadsEnabled = Boolean.TRUE.equals(
                environment.getProperty("spring.threads.virtual.enabled", Boolean.class, false)
        );
        List<String> activeProfiles = List.of(environment.getActiveProfiles());

        Map<String, String> components = new LinkedHashMap<>();
        components.put("backend", overallStatus);
        components.put("kafka", kafkaPublisherProvider.getIfAvailable() != null
                ? "CONFIGURED"
                : "NOT_CONFIGURED");
        components.put("websocket", "NOT_CONFIGURED");
        SimulatorService simulatorService = simulatorServiceProvider.getIfAvailable();
        components.put("simulator", simulatorService != null ? simulatorService.status().status() : "AVAILABLE");

        return new HealthResponse(
                overallStatus,
                serviceName,
                properties.environmentMode(),
                Runtime.version().toString(),
                virtualThreadsEnabled,
                activeProfiles,
                components,
                Instant.now(clock)
        );
    }
}
