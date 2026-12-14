
package com.tradepilot.controller;

import com.tradepilot.dto.PaperOrderRequest;
import com.tradepilot.service.PaperTradingService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/paper-trading")
public class PaperTradingController {

    private final PaperTradingService paperTradingService;

    public PaperTradingController(
            PaperTradingService paperTradingService) {
        this.paperTradingService = paperTradingService;
    }

    @PostMapping("/orders")
    public ResponseEntity<?> createOrder(
            @RequestBody PaperOrderRequest request) {
        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(paperTradingService.createOrder(request));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", exception.getMessage()));
        }
    }

    @GetMapping("/positions")
    public List<Map<String, Object>> getOpenPositions() {
        return paperTradingService.getOpenPositions();
    }

    @PostMapping("/positions/{orderId}/monitor")
    public ResponseEntity<?> monitorPosition(
            @PathVariable long orderId,
            @RequestParam double currentPrice) {
        try {
            return ResponseEntity.ok(
                    paperTradingService.monitorPosition(
                            orderId, currentPrice
                    )
            );
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", exception.getMessage()));
        }
    }

    @GetMapping("/history")
    public List<Map<String, Object>> getTradeHistory() {
        return paperTradingService.getTradeHistory();
    }
}