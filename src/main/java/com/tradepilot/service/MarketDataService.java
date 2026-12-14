
package com.tradepilot.service;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
public class MarketDataService {

    private final WebClient webClient;

    public MarketDataService() {
        this.webClient = WebClient.create("https://fapi.binance.com");
    }

    public Map<String, String> getPrice(String symbol) {
        validateSymbol(symbol);

        Map<String, Object> response = webClient.get()
                .uri("/fapi/v1/ticker/price?symbol={symbol}", symbol)
                .retrieve()
                .bodyToMono(new ParameterizedTypeReference<Map<String, Object>>() {})
                .block();

        if (response == null || response.get("price") == null) {
            throw new IllegalArgumentException(
                    "Unable to fetch market price"
            );
        }

        return Map.of(
                "symbol", response.get("symbol").toString(),
                "price", response.get("price").toString(),
                "source", "BINANCE_USDT_FUTURES"
        );
    }

    public List<List<Object>> getCandles(
            String symbol, String interval, int limit) {

        List<List<Object>> rawCandles =
                getRawCandles(symbol, interval, limit);

        return validateAndFilterCandles(rawCandles, interval);
    }

    public List<List<Object>> getRawCandles(
            String symbol, String interval, int limit) {

        validateSymbol(symbol);
        validateInterval(interval);
        validateLimit(limit);

        List<List<Object>> candles = webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/fapi/v1/klines")
                        .queryParam("symbol", symbol)
                        .queryParam("interval", interval)
                        .queryParam("limit", limit)
                        .build())
                .retrieve()
                .bodyToMono(
                        new ParameterizedTypeReference<List<List<Object>>>() {}
                )
                .block();

        if (candles == null || candles.isEmpty()) {
            throw new IllegalArgumentException(
                    "No market candles received from Binance"
            );
        }

        return candles;
    }

    /**
     * Fetches historical closed candles for backtesting.
     *
     * Unlike live market data validation, this method does not
     * reject old candles because historical data is expected to be old.
     */
    public List<List<Object>> getHistoricalCandles(
            String symbol, String interval, int limit) {

        List<List<Object>> rawCandles =
                getRawCandles(symbol, interval, limit);

        return validateHistoricalCandles(rawCandles, interval);
    }

    private List<List<Object>> validateHistoricalCandles(
            List<List<Object>> candles, String interval) {

        long now = System.currentTimeMillis();
        long intervalMillis = getIntervalMillis(interval);

        List<List<Object>> closedCandles = new ArrayList<>();

        long previousOpenTime = -1;

        for (List<Object> candle : candles) {

            if (candle == null || candle.size() < 12) {
                throw new IllegalArgumentException(
                        "Invalid historical candle structure"
                );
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
                    throw new IllegalArgumentException(
                            "Invalid historical candle timestamp"
                    );
                }

                if (!Double.isFinite(open)
                        || !Double.isFinite(high)
                        || !Double.isFinite(low)
                        || !Double.isFinite(close)
                        || !Double.isFinite(volume)) {

                    throw new IllegalArgumentException(
                            "Non-finite historical price or volume"
                    );
                }

                if (open <= 0 || high <= 0
                        || low <= 0 || close <= 0) {

                    throw new IllegalArgumentException(
                            "Non-positive historical candle price"
                    );
                }

                if (volume < 0) {
                    throw new IllegalArgumentException(
                            "Negative historical candle volume"
                    );
                }

                if (high < Math.max(open, close)
                        || low > Math.min(open, close)
                        || high < low) {

                    throw new IllegalArgumentException(
                            "Invalid historical OHLC candle"
                    );
                }

                if (previousOpenTime != -1) {

                    if (openTime <= previousOpenTime) {
                        throw new IllegalArgumentException(
                                "Duplicate or out-of-order historical candles"
                        );
                    }

                    if (openTime - previousOpenTime != intervalMillis) {
                        throw new IllegalArgumentException(
                                "Missing or irregular historical candles"
                        );
                    }
                }

                previousOpenTime = openTime;

                // Binance closeTime is the final millisecond of the candle.
                // Only candles whose closeTime has passed are included.
                if (closeTime < now) {
                    closedCandles.add(candle);
                }

            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(
                        "Unable to parse historical Binance candle data"
                );
            }
        }

        if (closedCandles.isEmpty()) {
            throw new IllegalArgumentException(
                    "No closed historical candles available"
            );
        }

        return closedCandles;
    }

    private List<List<Object>> validateAndFilterCandles(
            List<List<Object>> candles, String interval) {

        long now = System.currentTimeMillis();
        long intervalMillis = getIntervalMillis(interval);

        List<List<Object>> closedCandles = new ArrayList<>();

        long previousOpenTime = -1;
        long previousCloseTime = -1;

        for (List<Object> candle : candles) {

            if (candle == null || candle.size() < 12) {
                throw new IllegalArgumentException(
                        "Invalid candle structure received"
                );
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
                    throw new IllegalArgumentException(
                            "Invalid candle timestamp"
                    );
                }

                if (!Double.isFinite(open)
                        || !Double.isFinite(high)
                        || !Double.isFinite(low)
                        || !Double.isFinite(close)
                        || !Double.isFinite(volume)) {
                    throw new IllegalArgumentException(
                            "Non-finite price or volume detected"
                    );
                }

                if (open <= 0 || high <= 0
                        || low <= 0 || close <= 0) {
                    throw new IllegalArgumentException(
                            "Non-positive candle price detected"
                    );
                }

                if (volume < 0) {
                    throw new IllegalArgumentException(
                            "Negative candle volume detected"
                    );
                }

                if (high < Math.max(open, close)
                        || low > Math.min(open, close)
                        || high < low) {
                    throw new IllegalArgumentException(
                            "Invalid OHLC candle detected"
                    );
                }

                if (previousOpenTime != -1) {

                    if (openTime <= previousOpenTime) {
                        throw new IllegalArgumentException(
                                "Duplicate or out-of-order candles detected"
                        );
                    }

                    if (openTime - previousOpenTime > intervalMillis) {
                        throw new IllegalArgumentException(
                                "Missing candles detected"
                        );
                    }
                }

                previousOpenTime = openTime;

                if (closeTime < now) {
                    closedCandles.add(candle);
                    previousCloseTime = closeTime;
                }

            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException(
                        "Unable to parse Binance candle data"
                );
            }
        }

        if (closedCandles.size() < 30) {
            throw new IllegalArgumentException(
                    "Insufficient validated closed candles"
            );
        }

        if (previousCloseTime == -1
                || now - previousCloseTime > 2 * intervalMillis) {
            throw new IllegalArgumentException(
                    "Market data is stale"
            );
        }

        return closedCandles;
    }

    private void validateSymbol(String symbol) {
        if (symbol == null
                || !List.of("BTCUSDT", "ETHUSDT").contains(
                        symbol.toUpperCase())) {
            throw new IllegalArgumentException(
                    "Supported symbols: BTCUSDT, ETHUSDT"
            );
        }
    }

    private void validateInterval(String interval) {
        if (interval == null
                || !List.of("1m", "5m", "15m", "1h").contains(interval)) {
            throw new IllegalArgumentException(
                    "Supported intervals: 1m, 5m, 15m, 1h"
            );
        }
    }

    private void validateLimit(int limit) {
        if (limit < 1 || limit > 500) {
            throw new IllegalArgumentException(
                    "Limit must be between 1 and 500"
            );
        }
    }

    private long getIntervalMillis(String interval) {
        return switch (interval) {
            case "1m" -> 60_000L;
            case "5m" -> 300_000L;
            case "15m" -> 900_000L;
            case "1h" -> 3_600_000L;
            default -> throw new IllegalArgumentException(
                    "Unsupported interval: " + interval
            );
        };
    }
}
