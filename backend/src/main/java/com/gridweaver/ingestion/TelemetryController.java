package com.gridweaver.ingestion;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP boundary for validated simulated device telemetry.
 */
@RestController
@RequestMapping("/api/telemetry")
public class TelemetryController {

    private final TelemetryIngestionService telemetryIngestionService;

    public TelemetryController(TelemetryIngestionService telemetryIngestionService) {
        this.telemetryIngestionService = telemetryIngestionService;
    }

    @PostMapping
    public TelemetryIngestionResponse ingest(@Valid @RequestBody TelemetryIngestionRequest telemetry) {
        return telemetryIngestionService.ingest(telemetry);
    }
}
