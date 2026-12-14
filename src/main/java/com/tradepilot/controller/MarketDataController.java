
package com.tradepilot.controller;

import com.tradepilot.service.IndicatorsService;
import com.tradepilot.service.MarketDataService;
import com.tradepilot.service.MarketRegimeService;
import com.tradepilot.service.MarketScannerService;
import com.tradepilot.service.MarketDataValidationService;
import com.tradepilot.service.StrategyService;
import com.tradepilot.service.RiskManagementService;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/market")
public class MarketDataController {

    private final MarketDataService marketDataService;
    private final IndicatorsService indicatorsService;
    private final MarketScannerService marketScannerService;
    private final MarketRegimeService marketRegimeService;
    private final MarketDataValidationService validationService;
    private final StrategyService strategyService;
    private final RiskManagementService riskManagementService;

    public MarketDataController(
            MarketDataService marketDataService,
            IndicatorsService indicatorsService,
            MarketScannerService marketScannerService,
            MarketRegimeService marketRegimeService,
            MarketDataValidationService validationService,
            StrategyService strategyService,
            RiskManagementService riskManagementService) {

        this.marketDataService = marketDataService;
        this.indicatorsService = indicatorsService;
        this.marketScannerService = marketScannerService;
        this.marketRegimeService = marketRegimeService;
        this.validationService = validationService;
        this.strategyService = strategyService;
        this.riskManagementService = riskManagementService;
    }

    @GetMapping("/price/{symbol}")
    public Map<String, String> getPrice(@PathVariable String symbol) {
        try {
            return marketDataService.getPrice(symbol.toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, ex.getMessage()
            );
        }
    }

    @GetMapping("/candles/{symbol}")
    public List<List<Object>> getCandles(
            @PathVariable String symbol,
            @RequestParam(defaultValue = "5m") String interval,
            @RequestParam(defaultValue = "100") int limit) {
        try {
            return marketDataService.getCandles(
                    symbol.toUpperCase(), interval, limit
            );
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, ex.getMessage()
            );
        }
    }

    @GetMapping("/indicators/{symbol}")
    public Map<String, Object> getIndicators(
            @PathVariable String symbol,
            @RequestParam(defaultValue = "5m") String interval,
            @RequestParam(defaultValue = "100") int limit) {
        try {
            return indicatorsService.getIndicators(
                    symbol.toUpperCase(), interval, limit
            );
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, ex.getMessage()
            );
        }
    }

    @GetMapping("/scanner")
    public Map<String, Object> scanMarket(
            @RequestParam(defaultValue = "5m") String interval,
            @RequestParam(defaultValue = "100") int limit) {
        try {
            return marketScannerService.scanMarket(interval, limit);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, ex.getMessage()
            );
        }
    }

    @GetMapping("/regime")
    public Map<String, Object> scanRegimes(
            @RequestParam(defaultValue = "5m") String interval,
            @RequestParam(defaultValue = "100") int limit) {
        try {
            return marketRegimeService.scanRegimes(interval, limit);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, ex.getMessage()
            );
        }
    }

    @GetMapping("/validate/{symbol}")
    public Map<String, Object> validateMarketData(
            @PathVariable String symbol,
            @RequestParam(defaultValue = "5m") String interval,
            @RequestParam(defaultValue = "100") int limit) {
        try {
            return validationService.validateMarketData(
                    symbol.toUpperCase(), interval, limit
            );
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, ex.getMessage()
            );
        }
    }

    @GetMapping("/strategy")
    public Map<String, Object> analyzeStrategies(
            @RequestParam(defaultValue = "5m") String interval,
            @RequestParam(defaultValue = "100") int limit) {
        try {
            return strategyService.analyzeStrategies(interval, limit);
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, ex.getMessage()
            );
        }
    }

    @GetMapping("/risk")
    public Map<String, Object> evaluateRisk(
            @RequestParam double accountBalance,
            @RequestParam(defaultValue = "1.0") double riskPercent,
            @RequestParam(defaultValue = "5m") String interval,
            @RequestParam(defaultValue = "100") int limit) {
        try {
            return riskManagementService.evaluateRisk(
                    accountBalance, riskPercent, interval, limit
            );
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, ex.getMessage()
            );
        }
    }
}
