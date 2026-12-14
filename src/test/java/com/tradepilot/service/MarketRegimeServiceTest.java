
package com.tradepilot.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MarketRegimeServiceTest {

    @Mock
    private MarketDataService marketDataService;

    @InjectMocks
    private MarketRegimeService regimeService;

    @Test
    void shouldCalculateDirectionalIndicators() {

        when(marketDataService.getCandles(
                anyString(), anyString(), anyInt()
        )).thenReturn(createUpwardCandles(60));

        Map<String, Object> response =
                regimeService.scanRegimes("5m", 60);

        List<?> results = (List<?>) response.get("results");

        Map<?, ?> btc = (Map<?, ?>) results.get(0);

        assertNotNull(btc.get("adx14"));
        assertNotNull(btc.get("atr14"));
        assertNotNull(btc.get("plusDI14"));
        assertNotNull(btc.get("minusDI14"));

        assertTrue(((Number) btc.get("plusDI14")).doubleValue() > 0);
        assertEquals(
                0.0,
                ((Number) btc.get("minusDI14")).doubleValue()
        );

        assertEquals(false, btc.get("executionEnabled"));
    }

    @Test
    void shouldRejectInsufficientCandles() {

        when(marketDataService.getCandles(
                anyString(), anyString(), anyInt()
        )).thenReturn(createUpwardCandles(10));

        assertThrows(
                IllegalArgumentException.class,
                () -> regimeService.scanRegimes("5m", 10)
        );
    }

    private List<List<Object>> createUpwardCandles(int count) {

        List<List<Object>> candles = new ArrayList<>();

        for (int i = 0; i < count; i++) {

            double close = 100 + i;
            double high = close + 2;
            double low = close - 2;

            List<Object> candle = new ArrayList<>();

            candle.add((long) i);
            candle.add(close - 1);
            candle.add(high);
            candle.add(low);
            candle.add(close);
            candle.add(100.0);
            candle.add((long) i + 1);
            candle.add(0.0);
            candle.add(0);
            candle.add(0.0);
            candle.add(0.0);
            candle.add("0");

            candles.add(candle);
        }

        return candles;
    }
}
