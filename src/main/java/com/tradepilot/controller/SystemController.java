
package com.tradepilot.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/system")
public class SystemController {

    @GetMapping("/status")
    public Map<String, Object> getSystemStatus() {

        return Map.of(
            "application", "TradePilot AI",
            "status", "RUNNING",
            "mode", "PAPER",
            "liveTradingEnabled", false
        );
    }
}
