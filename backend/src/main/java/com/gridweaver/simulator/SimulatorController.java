package com.gridweaver.simulator;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** REST endpoints for controlled simulated virtual-thread workload runs. */
@RestController
@RequestMapping("/api/simulator")
public class SimulatorController {

    private final SimulatorService simulatorService;

    public SimulatorController(SimulatorService simulatorService) {
        this.simulatorService = simulatorService;
    }

    @PostMapping("/start")
    public SimulatorRunResponse start(@Valid @RequestBody(required = false) SimulatorRunRequest request) {
        return simulatorService.start(request);
    }

    @GetMapping("/status")
    public SimulatorRunResponse status() {
        return simulatorService.status();
    }

    @PostMapping("/stop")
    public SimulatorRunResponse stop() {
        return simulatorService.stop();
    }
}
