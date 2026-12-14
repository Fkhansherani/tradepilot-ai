
package com.tradepilot.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StrategySignalQualityService {

    private static final List<String> SYMBOLS =
            List.of("BTCUSDT", "ETHUSDT");

    private final StrategyService strategyService;
    private final IndicatorsService indicatorsService;
    private final MarketRegimeService regimeService;

    public StrategySignalQualityService(
            StrategyService strategyService,
            IndicatorsService indicatorsService,
            MarketRegimeService regimeService) {

        this.strategyService = strategyService;
        this.indicatorsService = indicatorsService;
        this.regimeService = regimeService;
    }

    public Map<String, Object> evaluate(
            String interval, int limit) {

        if (interval == null || interval.isBlank()) {
            throw new IllegalArgumentException(
                    "Interval is required"
            );
        }

        if (limit < 50 || limit > 500) {
            throw new IllegalArgumentException(
                    "Limit must be between 50 and 500"
            );
        }

        Map<String, Object> strategies =
                strategyService.analyzeStrategies(interval, limit);

        Map<String, Object> regimes =
                regimeService.scanRegimes(interval, limit);

        List<Map<String, Object>> results = new ArrayList<>();

        for (String symbol : SYMBOLS) {
            results.add(evaluateSymbol(
                    symbol, interval, limit, strategies, regimes
            ));
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put(
                "agent",
                "TRADEPILOT_STRATEGY_SIGNAL_QUALITY_AGENT"
        );
        response.put("interval", interval);
        response.put("symbolsEvaluated", results.size());
        response.put("mode", "QUALITY_ANALYSIS_ONLY");
        response.put("executionEnabled", false);
        response.put("liveTradingEnabled", false);
        response.put("results", results);

        return response;
    }

    private Map<String, Object> evaluateSymbol(
            String symbol,
            String interval,
            int limit,
            Map<String, Object> strategies,
            Map<String, Object> regimes) {

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("symbol", symbol);
        result.put("interval", interval);

        try {
            Map<String, Object> strategy =
                    findSymbolResult(strategies, symbol);

            Map<String, Object> regime =
                    findSymbolResult(regimes, symbol);

            if (strategy == null || regime == null) {
                throw new IllegalArgumentException(
                        "Strategy or regime data unavailable"
                );
            }

            Map<String, Object> indicators =
                    indicatorsService.getIndicators(
                            symbol, interval, limit
                    );

            String signal = string(strategy, "signal");
            String trend = string(indicators, "trend");

            // Scanner bias is optional for NO_TRADE results.
            String marketBias = optionalString(
                    strategy, "marketBias", "NEUTRAL"
            );

            String marketRegime =
                    string(regime, "marketRegime");

            String volatility =
                    string(regime, "volatility");

            double rsi = number(indicators, "rsi14");
            double macdHistogram =
                    number(indicators, "macdHistogram");

            double ema9 = number(indicators, "ema9");
            double ema21 = number(indicators, "ema21");
            double ema50 = number(indicators, "ema50");

            double adx = number(regime, "adx14");
            double plusDI = number(regime, "plusDI14");
            double minusDI = number(regime, "minusDI14");

            boolean actualSignal =
                    "LONG".equals(signal) || "SHORT".equals(signal);

            // Diagnostic side is not an actionable trade signal.
            String diagnosticSide = signal;

            if (!actualSignal) {
                if ("BULLISH".equals(trend)
                        && plusDI > minusDI) {
                    diagnosticSide = "LONG";
                } else if ("BEARISH".equals(trend)
                        && minusDI > plusDI) {
                    diagnosticSide = "SHORT";
                } else {
                    diagnosticSide = "NONE";
                }
            }

            // Only actual strategy signals are eligible
            // for actionable quality grading.
            String scoringSide = actualSignal
                    ? signal
                    : diagnosticSide;

            Map<String, Object> components =
                    new LinkedHashMap<>();

            List<String> rejectionReasons =
                    new ArrayList<>();

            int score = 0;

            // 1. EMA alignment: 20 points

            boolean emaAligned = "LONG".equals(scoringSide)
                    ? ema9 > ema21 && ema21 > ema50
                    : "SHORT".equals(scoringSide)
                    && ema9 < ema21 && ema21 < ema50;

            int emaScore = emaAligned ? 20 : 0;

            if (!emaAligned) {
                rejectionReasons.add(
                        "EMA trend alignment failed"
                );
            }

            components.put(
                    "emaTrend",
                    component(emaScore, 20, emaAligned)
            );

            score += emaScore;

            // 2. RSI confirmation: 15 points

            boolean rsiAligned = "LONG".equals(scoringSide)
                    ? rsi > 40 && rsi < 70
                    : "SHORT".equals(scoringSide)
                    && rsi > 30 && rsi < 60;

            int rsiScore = rsiAligned ? 15 : 0;

            if (!rsiAligned) {
                rejectionReasons.add(
                        "RSI confirmation failed"
                );
            }

            components.put(
                    "rsi",
                    component(rsiScore, 15, rsiAligned)
            );

            score += rsiScore;

            // 3. MACD confirmation: 15 points

            boolean macdAligned = "LONG".equals(scoringSide)
                    ? macdHistogram > 0
                    : "SHORT".equals(scoringSide)
                    && macdHistogram < 0;

            int macdScore = macdAligned ? 15 : 0;

            if (!macdAligned) {
                rejectionReasons.add(
                        "MACD direction confirmation failed"
                );
            }

            components.put(
                    "macd",
                    component(macdScore, 15, macdAligned)
            );

            score += macdScore;

            // 4. Market scanner bias: 10 points

            boolean scannerAligned = "LONG".equals(scoringSide)
                    ? "BULLISH_BIAS".equals(marketBias)
                    : "SHORT".equals(scoringSide)
                    && "BEARISH_BIAS".equals(marketBias);

            int scannerScore = scannerAligned ? 10 : 0;

            if (!scannerAligned) {
                rejectionReasons.add(
                        "Market scanner bias is not aligned"
                );
            }

            components.put(
                    "scannerBias",
                    component(scannerScore, 10, scannerAligned)
            );

            score += scannerScore;

            // 5. ADX and market regime: 15 points

            boolean regimeAligned =
                    "TRENDING".equals(marketRegime)
                    && adx >= 25;

            int regimeScore;

            if (regimeAligned) {
                regimeScore = 15;
            } else if ("TRANSITIONING".equals(marketRegime)) {
                regimeScore = 7;
            } else {
                regimeScore = 0;
            }

            if (!regimeAligned) {
                rejectionReasons.add(
                        "Market regime is not strongly trending"
                );
            }

            components.put(
                    "adxRegime",
                    component(regimeScore, 15, regimeAligned)
            );

            score += regimeScore;

            // 6. Directional indicators: 15 points

            boolean diAligned = "LONG".equals(scoringSide)
                    ? plusDI > minusDI
                    : "SHORT".equals(scoringSide)
                    && minusDI > plusDI;

            int diScore = diAligned ? 15 : 0;

            if (!diAligned) {
                rejectionReasons.add(
                        "Directional indicator confirmation failed"
                );
            }

            components.put(
                    "directionalIndicator",
                    component(diScore, 15, diAligned)
            );

            score += diScore;

            // 7. Volatility: 10 points

            int volatilityScore;

            if ("NORMAL".equals(volatility)) {
                volatilityScore = 10;
            } else if ("LOW".equals(volatility)) {
                volatilityScore = 8;
            } else {
                volatilityScore = 0;

                rejectionReasons.add(
                        "Volatility is too high"
                );
            }

            components.put(
                    "volatility",
                    component(
                            volatilityScore,
                            10,
                            volatilityScore > 0
                    )
            );

            score += volatilityScore;

            // Diagnostic grade describes indicator alignment.
            String diagnosticGrade = grade(score);

            // Actual quality grade only exists when
            // StrategyService generates LONG or SHORT.
            String qualityGrade = actualSignal
                    ? diagnosticGrade
                    : "NOT_APPLICABLE";

            String status;

            if (!actualSignal) {
                status = "NO_STRATEGY_SIGNAL";

                rejectionReasons.add(
                        "Strategy engine did not generate a trade signal"
                );
            } else if (score >= 75) {
                status = "HIGH_QUALITY";
            } else if (score >= 55) {
                status = "MODERATE_QUALITY";
            } else {
                status = "LOW_QUALITY";
            }

            // Signal information

            result.put("strategySignal", signal);

            // NONE unless the strategy generated an actual signal.
            result.put(
                    "evaluationSide",
                    actualSignal ? signal : "NONE"
            );

            // Diagnostic direction is kept separate.
            result.put("diagnosticSide", diagnosticSide);

            result.put(
                    "qualityScore",
                    actualSignal ? score : null
            );

            result.put(
                    "qualityGrade",
                    qualityGrade
            );

            result.put("diagnosticScore", score);
            result.put("diagnosticGrade", diagnosticGrade);

            result.put("qualityMaximum", 100);
            result.put("signalQualityStatus", status);

            result.put("components", components);
            result.put("rejectionReasons", rejectionReasons);

            // Indicator values

            result.put("ema9", ema9);
            result.put("ema21", ema21);
            result.put("ema50", ema50);

            result.put("rsi14", rsi);
            result.put("macdHistogram", macdHistogram);

            result.put("adx14", adx);
            result.put("plusDI14", plusDI);
            result.put("minusDI14", minusDI);

            result.put("marketBias", marketBias);
            result.put("marketRegime", marketRegime);
            result.put("volatility", volatility);

            // Safety metadata

            result.put(
                    "scoreType",
                    "HEURISTIC_NOT_PROBABILITY"
            );

            result.put("strategyModified", false);
            result.put("executionEnabled", false);

        } catch (RuntimeException ex) {

            result.put("strategySignal", "NO_TRADE");
            result.put("evaluationSide", "NONE");

            result.put("qualityScore", null);
            result.put("qualityGrade", "NOT_APPLICABLE");

            result.put("signalQualityStatus", "EVALUATION_FAILED");
            result.put("reason", ex.getMessage());

            result.put("executionEnabled", false);
        }

        return result;
    }

    private String grade(int score) {

        if (score >= 75) {
            return "HIGH";
        }

        if (score >= 55) {
            return "MODERATE";
        }

        return "LOW";
    }

    private Map<String, Object> component(
            int score,
            int maximum,
            boolean passed) {

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("score", score);
        result.put("maximum", maximum);
        result.put("passed", passed);

        return result;
    }

    private Map<String, Object> findSymbolResult(
            Map<String, Object> response,
            String symbol) {

        Object resultsObject = response.get("results");

        if (!(resultsObject instanceof List<?> results)) {
            return null;
        }

        for (Object item : results) {

            if (item instanceof Map<?, ?> map
                    && symbol.equals(map.get("symbol"))) {

                Map<String, Object> found =
                        new LinkedHashMap<>();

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
            Map<String, Object> data,
            String key) {

        Object value = data.get(key);

        if (!(value instanceof Number)) {
            throw new IllegalArgumentException(
                    "Missing or invalid numeric field: " + key
            );
        }

        double number = ((Number) value).doubleValue();

        if (!Double.isFinite(number)) {
            throw new IllegalArgumentException(
                    "Non-finite numeric field: " + key
            );
        }

        return number;
    }

    private String string(
            Map<String, Object> data,
            String key) {

        Object value = data.get(key);

        if (value == null) {
            throw new IllegalArgumentException(
                    "Missing field: " + key
            );
        }

        return value.toString();
    }

    private String optionalString(
            Map<String, Object> data,
            String key,
            String defaultValue) {

        Object value = data.get(key);

        if (value == null) {
            return defaultValue;
        }

        return value.toString();
    }
}
