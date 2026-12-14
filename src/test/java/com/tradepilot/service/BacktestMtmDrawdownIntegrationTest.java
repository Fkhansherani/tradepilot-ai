
package com.tradepilot.service;

import com.tradepilot.dto.BacktestRequest;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BacktestMtmDrawdownIntegrationTest {

    @Test
    void shouldIncludeTemporaryUnrealizedLossInMaximumDrawdown()
            throws Exception {

        MarketDataService marketDataService =
                mock(MarketDataService.class);

        BacktestService service =
                new BacktestService(marketDataService);

        BacktestRequest request = new BacktestRequest();
        request.setSymbol("BTCUSDT");
        request.setInterval("5m");
        request.setLimit(100);
        request.setInitialCapital(1000);
        request.setRiskPercent(1);
        request.setFeePercent(0);
        request.setSlippagePercent(0.1);

        List<List<Object>> candles = createBullishCandles(50);

        double previousClose = Double.parseDouble(
                candles.get(candles.size() - 1).get(4).toString()
        );

        // Candle 50: LONG entry candle.
        addCandle(
                candles,
                50,
                previousClose,
                previousClose + 0.5,
                previousClose - 2.5,
                previousClose - 2.0
        );

        // Candle 51: Temporary unrealized loss.
        addCandle(
                candles,
                51,
                previousClose - 2.0,
                previousClose - 1.8,
                previousClose - 3.7,
                previousClose - 3.5
        );

        // Candle 52: Recovery and profitable final close.
        addCandle(
                candles,
                52,
                previousClose - 3.5,
                previousClose + 1.2,
                previousClose - 3.7,
                previousClose + 1.0
        );

        when(marketDataService.getHistoricalCandles(
                "BTCUSDT", "5m", 100
        )).thenReturn(candles);

        Map<String, Object> response =
                service.runBacktest(request);

        double maximumDrawdown =
                ((Number) response.get("maximumDrawdown")).doubleValue();

        double netPnl =
                ((Number) response.get("netPnl")).doubleValue();

        int totalTrades =
                ((Number) response.get("totalTrades")).intValue();

        assertTrue(
                maximumDrawdown > 0,
                "Temporary unrealized loss should create drawdown"
        );

        assertTrue(
                netPnl > 0,
                "Trade should finish with positive net PnL"
        );

        assertEquals(1, totalTrades);

        assertEquals(
                "MARK_TO_MARKET_EQUITY",
                response.get("maximumDrawdownBasis")
        );

        assertEquals(
                true,
                response.get("drawdownIncludesUnrealizedPnl")
        );

        System.out.println("Maximum Drawdown: " + maximumDrawdown);
        System.out.println("Net PnL: " + netPnl);
        System.out.println("Total Trades: " + totalTrades);
    }

    private List<List<Object>> createBullishCandles(int count) {

        List<List<Object>> candles = new ArrayList<>();

        double close = 100.0;
        double[] pattern = {1.0, -2.0, 3.0};

        for (int i = 0; i < count; i++) {

            double open = close;

            if (i > 0) {
                close += pattern[(i - 1) % pattern.length];
            }

            double high = Math.max(open, close) + 0.5;
            double low = Math.min(open, close) - 0.5;

            addCandle(candles, i, open, high, low, close);
        }

        return candles;
    }

    private void addCandle(
            List<List<Object>> candles,
            int index,
            double open,
            double high,
            double low,
            double close) {

        List<Object> candle = new ArrayList<>();

        candle.add((long) index * 300000);
        candle.add(Double.toString(open));
        candle.add(Double.toString(high));
        candle.add(Double.toString(low));
        candle.add(Double.toString(close));
        candle.add("10");

        candles.add(candle);
    }
}

