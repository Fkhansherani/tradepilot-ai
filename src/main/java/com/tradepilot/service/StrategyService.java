
package com.tradepilot.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StrategyService {

    private static final List<String> SYMBOLS =
            List.of("BTCUSDT", "ETHUSDT");

    private final MarketDataValidationService validationService;
    private final IndicatorsService indicatorsService;
    private final MarketScannerService scannerService;
    private final MarketRegimeService regimeService;

    public StrategyService(
            MarketDataValidationService validationService,
            IndicatorsService indicatorsService,
            MarketScannerService scannerService,
            MarketRegimeService regimeService) {

        this.validationService = validationService;
        this.indicatorsService = indicatorsService;
        this.scannerService = scannerService;
        this.regimeService = regimeService;
    }

    public Map<String, Object> analyzeStrategies(
            String interval, int limit) {

        Map<String, Object> scannerData =
                scannerService.scanMarket(interval, limit);

        Map<String, Object> regimeData =
                regimeService.scanRegimes(interval, limit);

        List<Map<String, Object>> results = new ArrayList<>();

        for (String symbol : SYMBOLS) {
            results.add(analyzeSymbol(
                    symbol, interval, limit, scannerData, regimeData
            ));
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("agent", "TRADEPILOT_STRATEGY_AGENT");
        response.put("interval", interval);
        response.put("symbolsAnalyzed", results.size());
        response.put("mode", "ANALYSIS_ONLY");
        response.put("executionEnabled", false);
        response.put("results", results);

        return response;
    }

    private Map<String, Object> analyzeSymbol(
            String symbol,
            String interval,
            int limit,
            Map<String, Object> scannerData,
            Map<String, Object> regimeData) {

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("symbol", symbol);
        result.put("interval", interval);

        try {
            Map<String, Object> validation =
                    validationService.validateMarketData(
                            symbol, interval, limit
                    );

            if (!Boolean.TRUE.equals(validation.get("valid"))) {
                return noTrade(
                        result,
                        "Market data validation failed",
                        validation.get("errors")
                );
            }

            Map<String, Object> indicators =
                    indicatorsService.getIndicators(
                            symbol, interval, limit
                    );

            Map<String, Object> scanner =
                    findSymbolResult(scannerData, symbol);

            Map<String, Object> regime =
                    findSymbolResult(regimeData, symbol);

            if (scanner == null || regime == null) {
                return noTrade(
                        result,
                        "Scanner or regime data unavailable",
                        null
                );
            }

            double price = number(indicators, "currentPrice");
            double rsi = number(indicators, "rsi14");
            double macdHistogram =
                    number(indicators, "macdHistogram");

            double atr = number(regime, "atr14");
            double volatilityRatio =
                    number(regime, "volatilityRatio");

            String trend = string(indicators, "trend");
            String marketBias = string(scanner, "marketBias");
            String marketRegime = string(regime, "marketRegime");
            String volatility = string(regime, "volatility");

            if (price <= 0 || atr <= 0) {
                return noTrade(
                        result,
                        "Invalid price or ATR value",
                        null
                );
            }

            int score = 0;

            if ("BULLISH".equals(trend)) {
                score += 2;
            } else if ("BEARISH".equals(trend)) {
                score -= 2;
            }

            if ("BULLISH_BIAS".equals(marketBias)) {
                score += 2;
            } else if ("BEARISH_BIAS".equals(marketBias)) {
                score -= 2;
            }

            if (rsi > 50) {
                score++;
            } else if (rsi < 50) {
                score--;
            }

            if (macdHistogram > 0) {
                score++;
            } else if (macdHistogram < 0) {
                score--;
            }

            boolean trending =
                    "TRENDING".equals(marketRegime);

            boolean highVolatility =
                    "HIGH".equals(volatility)
                            || volatilityRatio >= 1.5;

            boolean longConditions =
                    score >= 4
                    && "BULLISH".equals(trend)
                    && macdHistogram > 0
                    && rsi > 40
                    && rsi < 70;

            boolean shortConditions =
                    score <= -4
                    && "BEARISH".equals(trend)
                    && macdHistogram < 0
                    && rsi > 30
                    && rsi < 60;

            String signal = "NO_TRADE";
            String reason = "Strategy conditions are not aligned";

            if (!trending) {
                reason = "Market regime is not trending";
            } else if (highVolatility) {
                reason = "Volatility is too high";
            } else if (longConditions) {
                signal = "LONG";
                reason = "Bullish indicators are aligned";
            } else if (shortConditions) {
                signal = "SHORT";
                reason = "Bearish indicators are aligned";
            }

            double riskDistance = atr * 1.5;

            Double entry = null;
            Double stopLoss = null;
            Double target1 = null;
            Double target2 = null;
            Double riskReward1 = null;
            Double riskReward2 = null;

            if ("LONG".equals(signal)) {
                entry = round(price);
                stopLoss = round(price - riskDistance);
                target1 = round(price + riskDistance);
                target2 = round(price + (riskDistance * 2));

                riskReward1 = 1.0;
                riskReward2 = 2.0;

            } else if ("SHORT".equals(signal)) {
                entry = round(price);
                stopLoss = round(price + riskDistance);
                target1 = round(price - riskDistance);
                target2 = round(price - (riskDistance * 2));

                riskReward1 = 1.0;
                riskReward2 = 2.0;
            }

            int confidence = "NO_TRADE".equals(signal)
                    ? 0
                    : Math.min(95, 50 + (Math.abs(score) * 7));

            result.put("signal", signal);
            result.put("score", score);
            result.put("confidenceScore", confidence);
            result.put("confidenceType", "HEURISTIC_NOT_PROBABILITY");
            result.put("reason", reason);

            result.put("currentPrice", round(price));
            result.put("rsi14", round(rsi));
            result.put("trend", trend);
            result.put("macdHistogram", round(macdHistogram));
            result.put("marketBias", marketBias);
            result.put("marketRegime", marketRegime);
            result.put("volatility", volatility);
            result.put("atr14", round(atr));

            result.put("entry", entry);
            result.put("stopLoss", stopLoss);
            result.put("target1", target1);
            result.put("target2", target2);
            result.put("riskReward1", riskReward1);
            result.put("riskReward2", riskReward2);

            result.put("analysisOnly", true);
            result.put("executionEnabled", false);

        } catch (RuntimeException ex) {
            result.put("signal", "NO_TRADE");
            result.put("reason", "Analysis failed: " + ex.getMessage());
            result.put("analysisOnly", true);
            result.put("executionEnabled", false);
        }

        return result;
    }

    private Map<String, Object> findSymbolResult(
            Map<String, Object> response, String symbol) {

        Object resultsObject = response.get("results");

        if (!(resultsObject instanceof List<?> results)) {
            return null;
        }

        for (Object item : results) {
            if (item instanceof Map<?, ?> map
                    && symbol.equals(map.get("symbol"))) {

                Map<String, Object> found = new LinkedHashMap<>();

                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    found.put(
                            entry.getKey().toString(),
                            entry.getValue()
                    );
                }

                return found;
            }
        }

        return null;
    }

    private double number(
            Map<String, Object> data, String key) {

        Object value = data.get(key);

        if (value == null) {
            throw new IllegalArgumentException(
                    "Missing numeric field: " + key
            );
        }

        return Double.parseDouble(value.toString());
    }

    private String string(
            Map<String, Object> data, String key) {

        Object value = data.get(key);

        if (value == null) {
            throw new IllegalArgumentException(
                    "Missing field: " + key
            );
        }

        return value.toString();
    }

    private Map<String, Object> noTrade(
            Map<String, Object> result,
            String reason,
            Object details) {

        result.put("signal", "NO_TRADE");
        result.put("score", 0);
        result.put("confidenceScore", 0);
        result.put("reason", reason);

        if (details != null) {
            result.put("details", details);
        }

        result.put("entry", null);
        result.put("stopLoss", null);
        result.put("target1", null);
        result.put("target2", null);
        result.put("analysisOnly", true);
        result.put("executionEnabled", false);

        return result;
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
