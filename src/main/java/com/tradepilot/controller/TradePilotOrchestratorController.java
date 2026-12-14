
package com.tradepilot.controller;

import com.tradepilot.dto.OrchestratorRequest;
import com.tradepilot.service.TradePilotOrchestratorService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/orchestrator")
public class TradePilotOrchestratorController {

    private final TradePilotOrchestratorService orchestratorService;

    public TradePilotOrchestratorController(
            TradePilotOrchestratorService orchestratorService) {
        this.orchestratorService = orchestratorService;
    }

    @PostMapping("/analyze")
    public ResponseEntity<Map<String, Object>> analyze(
            @RequestBody OrchestratorRequest request) {

        try {
            return ResponseEntity.ok(
                    orchestratorService.analyze(request)
            );

        } catch (IllegalArgumentException exception) {

            Map<String, Object> error = new LinkedHashMap<>();

            error.put("status", "BAD_REQUEST");
            error.put("message", exception.getMessage());

            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(error);
        }
    }
}
