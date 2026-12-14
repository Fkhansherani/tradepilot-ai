
package com.tradepilot.controller;

import com.tradepilot.service.PaperTradingLearningService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/paper-trading")
public class PaperTradingLearningController {

    private final PaperTradingLearningService learningService;

    public PaperTradingLearningController(
            PaperTradingLearningService learningService) {
        this.learningService = learningService;
    }

    @GetMapping("/learning")
    public Map<String, Object> evaluateLearning() {
        return learningService.evaluateHistoricalPerformance();
    }
}
