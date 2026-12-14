package com.tradepilot.api;

import com.tradepilot.domain.TradingModels.AnalysisRequest;
import com.tradepilot.service.TradingService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class TradingController {
    private final TradingService service;
    public TradingController(TradingService service) { this.service = service; }
    @PostMapping("/analyze") public Map<String, Object> analyze(@Valid @RequestBody AnalysisRequest request) {
        return service.analyzeAndPaperTrade(request);
    }
    @GetMapping("/paper/orders") public Map<String, ?> orders() { return service.orders(); }
    @GetMapping("/mode") public Map<String, String> mode() {
        return Map.of("mode", "PAPER", "liveTradingEnabled", "false");
    }
}
