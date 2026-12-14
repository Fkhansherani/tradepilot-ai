
package com.tradepilot.controller;

import com.tradepilot.dto.PortfolioRiskRequest;
import com.tradepilot.service.PortfolioRiskService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/portfolio")
public class PortfolioRiskController {

    private final PortfolioRiskService portfolioRiskService;

    public PortfolioRiskController(
            PortfolioRiskService portfolioRiskService) {
        this.portfolioRiskService = portfolioRiskService;
    }

    @PostMapping("/risk")
    public ResponseEntity<Map<String, Object>> evaluatePortfolio(
            @RequestBody PortfolioRiskRequest request) {

        try {
            return ResponseEntity.ok(
                    portfolioRiskService.evaluatePortfolio(request)
            );
        } catch (IllegalArgumentException exception) {
            return ResponseEntity
                    .status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("error", exception.getMessage()));
        }
    }
}
