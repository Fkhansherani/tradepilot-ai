
package com.tradepilot.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MarketScannerService {

    private final IndicatorsService indicatorsService;

    private static final List<String> SYMBOLS =
            List.of("BTCUSDT", "ETHUSDT");

    public MarketScannerService(IndicatorsService indicatorsService) {
        this.indicatorsService = indicatorsService;
    }

    public Map<String, Object> scanMarket(
            String interval, int limit) {

        List<Map<String, Object>> results = new ArrayList<>();

        for (String symbol : SYMBOLS) {

            Map<String, Object> indicators =
                    indicatorsService.getIndicators(
                            symbol, interval, limit
                    );

            int score = calculateScore(indicators);

            Map<String, Object> result = new LinkedHashMap<>();

            result.put("symbol", symbol);
            result.put("interval", interval);
            result.put("currentPrice", indicators.get("currentPrice"));
            result.put("rsi14", indicators.get("rsi14"));
            result.put("trend", indicators.get("trend"));
            result.put("macdHistogram",
                    indicators.get("macdHistogram"));
            result.put("volume", indicators.get("currentVolume"));
            result.put("score", score);
            result.put("marketBias", getMarketBias(score));
            result.put("analysisOnly", true);

            results.add(result);
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("scanner", "TRADEPILOT_AI");
        response.put("interval", interval);
        response.put("symbolsScanned", results.size());
        response.put("mode", "ANALYSIS_ONLY");
        response.put("results", results);

        return response;
    }

    private int calculateScore(Map<String, Object> indicators) {

        int score = 0;

        String trend = (String) indicators.get("trend");

        double rsi = ((Number) indicators.get("rsi14")).doubleValue();

        double histogram = ((Number)
                indicators.get("macdHistogram")).doubleValue();

        if ("BULLISH".equals(trend)) {
            score += 2;
        } else if ("BEARISH".equals(trend)) {
            score -= 2;
        }

        if (rsi > 50) {
            score += 1;
        } else if (rsi < 50) {
            score -= 1;
        }

        if (histogram > 0) {
            score += 1;
        } else if (histogram < 0) {
            score -= 1;
        }

        return score;
    }

    private String getMarketBias(int score) {

        if (score >= 2) {
            return "BULLISH_BIAS";
        }

        if (score <= -2) {
            return "BEARISH_BIAS";
        }

        return "NEUTRAL";
    }
}
