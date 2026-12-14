package com.tradepilot.service;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class BacktestSignalDiagnosticTest {

    @Test
    void shouldGenerateLongSignalForBullishSyntheticCandles() throws Exception {

        BacktestService service =
                new BacktestService(mock(MarketDataService.class));

        List<List<Object>> candles = createBullishCandles(50);

        Method method = BacktestService.class.getDeclaredMethod(
                "calculateSignal",
                List.class
        );

        method.setAccessible(true);

        Object signal = method.invoke(service, candles);

        Field directionField =
                signal.getClass().getDeclaredField("direction");

        Field atrField =
                signal.getClass().getDeclaredField("atr");

        directionField.setAccessible(true);
        atrField.setAccessible(true);

        String direction = (String) directionField.get(signal);
        double atr = (double) atrField.get(signal);

        System.out.println("Generated signal: " + direction);
        System.out.println("Generated ATR: " + atr);

        assertEquals("LONG", direction);
        assertTrue(atr > 0, "ATR should be positive");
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

            List<Object> candle = new ArrayList<>();

            candle.add((long) i * 300000);
            candle.add(Double.toString(open));
            candle.add(Double.toString(high));
            candle.add(Double.toString(low));
            candle.add(Double.toString(close));
            candle.add("10");

            candles.add(candle);
        }

        return candles;
    }
}
