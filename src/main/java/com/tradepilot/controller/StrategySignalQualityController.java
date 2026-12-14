
package com.tradepilot.controller;

import com.tradepilot.service.StrategySignalQualityService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/market")
public class StrategySignalQualityController {

    private final StrategySignalQualityService qualityService;

    public StrategySignalQualityController(
            StrategySignalQualityService qualityService) {
        this.qualityService = qualityService;
    }

    @GetMapping("/strategy/quality")
    public ResponseEntity<Map<String, Object>> evaluateQuality(
            @RequestParam(defaultValue = "5m") String interval,
            @RequestParam(defaultValue = "100") int limit) {

        try {
            return ResponseEntity.ok(
                    qualityService.evaluate(interval, limit)
            );
        } catch (IllegalArgumentException ex) {
            return ResponseEntity.badRequest().build();
        } catch (RuntimeException ex) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .build();
        }
    }
}
