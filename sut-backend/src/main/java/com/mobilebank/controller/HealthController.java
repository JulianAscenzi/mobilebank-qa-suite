package com.mobilebank.controller;

import com.mobilebank.config.BugSimulationProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private final BugSimulationProperties bugProperties;

    public HealthController(BugSimulationProperties bugProperties) {
        this.bugProperties = bugProperties;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
                "status", "UP",
                "service", "mobilebank-sut",
                "seededBugs", bugProperties.isSeededBugs()
        ));
    }
}
