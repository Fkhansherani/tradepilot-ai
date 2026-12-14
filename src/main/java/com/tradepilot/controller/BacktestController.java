
package com.tradepilot.controller;

import com.tradepilot.dto.BacktestRequest;
import com.tradepilot.service.BacktestService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/backtesting")
public class BacktestController {

    private final BacktestService backtestService;

    public BacktestController(BacktestService backtestService) {
        this.backtestService = backtestService;
    }

    @PostMapping("/run")
    public Map<String, Object> runBacktest(
            @RequestBody BacktestRequest request) {

        return backtestService.runBacktest(request);
    }
}
