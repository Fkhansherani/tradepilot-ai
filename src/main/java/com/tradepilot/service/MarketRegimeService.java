
package com.tradepilot.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MarketRegimeService {

    private static final int PERIOD = 14;

    private static final List<String> SYMBOLS =
            List.of("BTCUSDT", "ETHUSDT");

    private final MarketDataService marketDataService;

    public MarketRegimeService(MarketDataService marketDataService) {
        this.marketDataService = marketDataService;
    }

    public Map<String, Object> scanRegimes(
            String interval, int limit) {

        List<Map<String, Object>> results = new ArrayList<>();

        for (String symbol : SYMBOLS) {
            results.add(analyzeSymbol(symbol, interval, limit));
        }

        Map<String, Object> response = new LinkedHashMap<>();

        response.put("agent", "TRADEPILOT_MARKET_REGIME_AGENT");
        response.put("interval", interval);
        response.put("symbolsAnalyzed", results.size());
        response.put("mode", "ANALYSIS_ONLY");
        response.put("executionEnabled", false);
        response.put("results", results);

        return response;
    }

    private Map<String, Object> analyzeSymbol(
            String symbol, String interval, int limit) {

        List<List<Object>> candles =
                marketDataService.getCandles(symbol, interval, limit);

        if (candles == null || candles.size() < 2 * PERIOD + 1) {
            throw new IllegalArgumentException(
                    "At least 29 candles are required for regime analysis"
            );
        }

        List<Double> highs = new ArrayList<>();
        List<Double> lows = new ArrayList<>();
        List<Double> closes = new ArrayList<>();

        for (List<Object> candle : candles) {
            highs.add(Double.parseDouble(candle.get(2).toString()));
            lows.add(Double.parseDouble(candle.get(3).toString()));
            closes.add(Double.parseDouble(candle.get(4).toString()));
        }

        double[] trueRanges = new double[candles.size()];
        double[] positiveDM = new double[candles.size()];
        double[] negativeDM = new double[candles.size()];

        for (int i = 1; i < candles.size(); i++) {

            double high = highs.get(i);
            double low = lows.get(i);

            double previousHigh = highs.get(i - 1);
            double previousLow = lows.get(i - 1);
            double previousClose = closes.get(i - 1);

            trueRanges[i] = Math.max(
                    high - low,
                    Math.max(
                            Math.abs(high - previousClose),
                            Math.abs(low - previousClose)
                    )
            );

            double upwardMove = high - previousHigh;
            double downwardMove = previousLow - low;

            positiveDM[i] =
                    upwardMove > downwardMove && upwardMove > 0
                            ? upwardMove : 0;

            negativeDM[i] =
                    downwardMove > upwardMove && downwardMove > 0
                            ? downwardMove : 0;
        }

        double smoothedTR = 0;
        double smoothedPositiveDM = 0;
        double smoothedNegativeDM = 0;

        for (int i = 1; i <= PERIOD; i++) {
            smoothedTR += trueRanges[i];
            smoothedPositiveDM += positiveDM[i];
            smoothedNegativeDM += negativeDM[i];
        }

        List<Double> dxValues = new ArrayList<>();

        addDX(
                dxValues,
                smoothedTR,
                smoothedPositiveDM,
                smoothedNegativeDM
        );

        for (int i = PERIOD + 1; i < candles.size(); i++) {

            smoothedTR =
                    smoothedTR - (smoothedTR / PERIOD) + trueRanges[i];

            smoothedPositiveDM =
                    smoothedPositiveDM
                            - (smoothedPositiveDM / PERIOD)
                            + positiveDM[i];

            smoothedNegativeDM =
                    smoothedNegativeDM
                            - (smoothedNegativeDM / PERIOD)
                            + negativeDM[i];

            addDX(
                    dxValues,
                    smoothedTR,
                    smoothedPositiveDM,
                    smoothedNegativeDM
            );
        }

        if (dxValues.size() < PERIOD) {
            throw new IllegalArgumentException(
                    "Not enough candles to calculate ADX"
            );
        }

        double adx = 0;

        for (int i = 0; i < PERIOD; i++) {
            adx += dxValues.get(i);
        }

        adx /= PERIOD;

        for (int i = PERIOD; i < dxValues.size(); i++) {
            adx = ((adx * (PERIOD - 1)) + dxValues.get(i)) / PERIOD;
        }

        double atr = smoothedTR / PERIOD;

        double plusDI = smoothedTR == 0
                ? 0 : (smoothedPositiveDM / smoothedTR) * 100;

        double minusDI = smoothedTR == 0
                ? 0 : (smoothedNegativeDM / smoothedTR) * 100;

        double currentPrice = closes.get(closes.size() - 1);

        double atrPercent = currentPrice == 0
                ? 0 : (atr / currentPrice) * 100;

        double averageTrueRangePercent =
                calculateAverageTrueRangePercent(
                        trueRanges, closes, 30
                );

        double volatilityRatio =
                averageTrueRangePercent == 0
                        ? 0
                        : atrPercent / averageTrueRangePercent;

        String regime = classifyRegime(adx);
        String volatility = classifyVolatility(volatilityRatio);

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("symbol", symbol);
        result.put("interval", interval);
        result.put("currentPrice", round(currentPrice));
        result.put("adx14", round(adx));
        result.put("plusDI14", round(plusDI));
        result.put("minusDI14", round(minusDI));
        result.put("atr14", round(atr));
        result.put("atrPercent", round(atrPercent));
        result.put("volatilityRatio", round(volatilityRatio));
        result.put("marketRegime", regime);
        result.put("volatility", volatility);
        result.put("analysisOnly", true);
        result.put("executionEnabled", false);

        return result;
    }

    private void addDX(
            List<Double> dxValues,
            double smoothedTR,
            double smoothedPositiveDM,
            double smoothedNegativeDM) {

        if (smoothedTR == 0) {
            dxValues.add(0.0);
            return;
        }

        double positiveDI =
                (smoothedPositiveDM / smoothedTR) * 100;

        double negativeDI =
                (smoothedNegativeDM / smoothedTR) * 100;

        double denominator = positiveDI + negativeDI;

        double dx = denominator == 0
                ? 0
                : (Math.abs(positiveDI - negativeDI) / denominator) * 100;

        dxValues.add(dx);
    }

    private double calculateAverageTrueRangePercent(
            double[] trueRanges,
            List<Double> closes,
            int lookback) {

        int start = Math.max(1, trueRanges.length - lookback);

        double totalPercent = 0;
        int count = 0;

        for (int i = start; i < trueRanges.length; i++) {

            double close = closes.get(i);

            if (close > 0) {
                totalPercent += (trueRanges[i] / close) * 100;
                count++;
            }
        }

        return count == 0 ? 0 : totalPercent / count;
    }

    private String classifyRegime(double adx) {

        if (adx >= 25) {
            return "TRENDING";
        }

        if (adx <= 20) {
            return "RANGING";
        }

        return "TRANSITIONING";
    }

    private String classifyVolatility(double ratio) {

        if (ratio >= 1.5) {
            return "HIGH";
        }

        if (ratio <= 0.7) {
            return "LOW";
        }

        return "NORMAL";
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
