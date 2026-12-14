
package com.tradepilot.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class MarketDataValidationService {

    private final MarketDataService marketDataService;

    public MarketDataValidationService(
            MarketDataService marketDataService) {
        this.marketDataService = marketDataService;
    }

    public Map<String, Object> validateMarketData(
            String symbol, String interval, int limit) {

        List<List<Object>> candles =
                marketDataService.getRawCandles(symbol, interval, limit);

        long now = System.currentTimeMillis();
        long intervalMillis = getIntervalMillis(interval);

        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        int incompleteCandles = 0;
        int closedCandles = 0;
        int duplicateCandles = 0;
        int missingCandles = 0;

        long previousOpenTime = -1;
        long lastClosedTime = -1;
        double lastClosedPrice = 0;

        for (List<Object> candle : candles) {

            if (candle == null || candle.size() < 12) {
                errors.add("Invalid candle structure");
                continue;
            }

            try {
                long openTime =
                        Long.parseLong(candle.get(0).toString());

                double open =
                        Double.parseDouble(candle.get(1).toString());

                double high =
                        Double.parseDouble(candle.get(2).toString());

                double low =
                        Double.parseDouble(candle.get(3).toString());

                double close =
                        Double.parseDouble(candle.get(4).toString());

                double volume =
                        Double.parseDouble(candle.get(5).toString());

                long closeTime =
                        Long.parseLong(candle.get(6).toString());

                if (openTime <= 0 || closeTime < openTime) {
                    errors.add("Invalid candle timestamp");
                    continue;
                }

                if (!Double.isFinite(open)
                        || !Double.isFinite(high)
                        || !Double.isFinite(low)
                        || !Double.isFinite(close)
                        || !Double.isFinite(volume)) {
                    errors.add("Non-finite price or volume detected");
                    continue;
                }

                if (open <= 0 || high <= 0
                        || low <= 0 || close <= 0) {
                    errors.add("Non-positive price detected");
                    continue;
                }

                if (volume < 0) {
                    errors.add("Negative volume detected");
                    continue;
                }

                if (high < Math.max(open, close)
                        || low > Math.min(open, close)
                        || high < low) {
                    errors.add("Invalid OHLC candle detected");
                    continue;
                }

                if (previousOpenTime != -1) {

                    if (openTime == previousOpenTime) {
                        duplicateCandles++;
                        errors.add("Duplicate candle detected");
                        continue;
                    }

                    if (openTime < previousOpenTime) {
                        errors.add("Candle timestamps out of order");
                        continue;
                    }

                    long difference = openTime - previousOpenTime;

                    if (difference > intervalMillis) {
                        long missing = (difference / intervalMillis) - 1;
                        missingCandles += (int) missing;
                    }
                }

                previousOpenTime = openTime;

                if (closeTime >= now) {
                    incompleteCandles++;
                } else {
                    closedCandles++;
                    lastClosedTime = closeTime;
                    lastClosedPrice = close;
                }

            } catch (NumberFormatException
                     | IndexOutOfBoundsException ex) {
                errors.add("Unable to parse candle data");
            }
        }

        if (missingCandles > 0) {
            errors.add("Missing candles detected: " + missingCandles);
        }

        if (incompleteCandles > 0) {
            warnings.add(
                    "Latest market candle is still incomplete"
            );
        }

        if (closedCandles < 30) {
            errors.add("At least 30 closed candles are required");
        }

        if (lastClosedTime == -1
                || now - lastClosedTime > 2 * intervalMillis) {
            errors.add("Market data is stale");
        }

        boolean isValid = errors.isEmpty();

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("agent", "TRADEPILOT_DATA_VALIDATION_AGENT");
        result.put("symbol", symbol);
        result.put("interval", interval);
        result.put("totalCandlesReceived", candles.size());
        result.put("closedCandles", closedCandles);
        result.put("incompleteCandles", incompleteCandles);
        result.put("duplicateCandles", duplicateCandles);
        result.put("missingCandles", missingCandles);
        result.put("lastClosedPrice", lastClosedPrice);
        result.put("status", isValid
                ? (warnings.isEmpty()
                    ? "VALID"
                    : "VALID_WITH_WARNINGS")
                : "INVALID");
        result.put("valid", isValid);
        result.put("errors", errors);
        result.put("warnings", warnings);
        result.put("mode", "VALIDATION_ONLY");

        return result;
    }

    private long getIntervalMillis(String interval) {
        return switch (interval) {
            case "1m" -> 60_000L;
            case "5m" -> 300_000L;
            case "15m" -> 900_000L;
            case "1h" -> 3_600_000L;
            default -> throw new IllegalArgumentException(
                    "Supported intervals: 1m, 5m, 15m, 1h"
            );
        };
    }
}
