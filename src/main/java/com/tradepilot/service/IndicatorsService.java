
package com.tradepilot.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class IndicatorsService {

    private final MarketDataService marketDataService;

    public IndicatorsService(MarketDataService marketDataService) {
        this.marketDataService = marketDataService;
    }

    public Map<String, Object> getIndicators(
            String symbol, String interval, int limit) {

        List<List<Object>> candles =
                marketDataService.getCandles(symbol, interval, limit);

        List<Double> closes = new ArrayList<>();
        List<Double> volumes = new ArrayList<>();

        for (List<Object> candle : candles) {
            closes.add(Double.parseDouble(candle.get(4).toString()));
            volumes.add(Double.parseDouble(candle.get(5).toString()));
        }

        if (closes.size() < 50) {
            throw new IllegalArgumentException(
                    "At least 50 candles are required"
            );
        }

        double ema9 = last(ema(closes, 9));
        double ema21 = last(ema(closes, 21));
        double ema50 = last(ema(closes, 50));

        double rsi14 = calculateRsi(closes, 14);

        List<Double> ema12Values = ema(closes, 12);
        List<Double> ema26Values = ema(closes, 26);

        List<Double> macdValues = new ArrayList<>();

        for (int i = 0; i < closes.size(); i++) {
            macdValues.add(
                    ema12Values.get(i) - ema26Values.get(i)
            );
        }

        List<Double> signalValues = ema(macdValues, 9);

        double macd = last(macdValues);
        double signal = last(signalValues);
        double histogram = macd - signal;

        double currentVolume = last(volumes);

        double averageVolume = volumes.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElse(0);

        String trend;

        if (ema9 > ema21 && ema21 > ema50) {
            trend = "BULLISH";
        } else if (ema9 < ema21 && ema21 < ema50) {
            trend = "BEARISH";
        } else {
            trend = "SIDEWAYS";
        }

        String rsiStatus;

        if (rsi14 >= 70) {
            rsiStatus = "OVERBOUGHT";
        } else if (rsi14 <= 30) {
            rsiStatus = "OVERSOLD";
        } else {
            rsiStatus = "NEUTRAL";
        }

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("symbol", symbol);
        result.put("interval", interval);
        result.put("candlesUsed", closes.size());
        result.put("currentPrice", round(last(closes)));
        result.put("rsi14", round(rsi14));
        result.put("rsiStatus", rsiStatus);
        result.put("ema9", round(ema9));
        result.put("ema21", round(ema21));
        result.put("ema50", round(ema50));
        result.put("trend", trend);
        result.put("macd", round(macd));
        result.put("macdSignal", round(signal));
        result.put("macdHistogram", round(histogram));
        result.put("currentVolume", round(currentVolume));
        result.put("averageVolume", round(averageVolume));

        return result;
    }

    private List<Double> ema(List<Double> values, int period) {

        List<Double> result = new ArrayList<>();

        double multiplier = 2.0 / (period + 1);
        double previousEma = values.get(0);

        result.add(previousEma);

        for (int i = 1; i < values.size(); i++) {

            double current = values.get(i);

            double currentEma =
                    (current - previousEma) * multiplier + previousEma;

            result.add(currentEma);
            previousEma = currentEma;
        }

        return result;
    }

    private double calculateRsi(List<Double> prices, int period) {

        double averageGain = 0;
        double averageLoss = 0;

        for (int i = 1; i <= period; i++) {

            double change = prices.get(i) - prices.get(i - 1);

            if (change > 0) {
                averageGain += change;
            } else {
                averageLoss += Math.abs(change);
            }
        }

        averageGain /= period;
        averageLoss /= period;

        for (int i = period + 1; i < prices.size(); i++) {

            double change = prices.get(i) - prices.get(i - 1);

            double gain = Math.max(change, 0);
            double loss = Math.max(-change, 0);

            averageGain =
                    ((averageGain * (period - 1)) + gain) / period;

            averageLoss =
                    ((averageLoss * (period - 1)) + loss) / period;
        }

        if (averageLoss == 0) {
            return averageGain == 0 ? 50 : 100;
        }

        double relativeStrength = averageGain / averageLoss;

        return 100 - (100 / (1 + relativeStrength));
    }

    private double last(List<Double> values) {
        return values.get(values.size() - 1);
    }

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
