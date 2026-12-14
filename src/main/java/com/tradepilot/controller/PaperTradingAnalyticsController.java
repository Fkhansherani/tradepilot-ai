
package com.tradepilot.controller;

import com.tradepilot.service.PaperTradingAnalyticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/paper-trading")
public class PaperTradingAnalyticsController {

    private final PaperTradingAnalyticsService analyticsService;

    public PaperTradingAnalyticsController(
            PaperTradingAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/analytics")
    public Map<String, Object> getAnalytics() {
        return analyticsService.getPerformanceAnalytics();
    }
}
