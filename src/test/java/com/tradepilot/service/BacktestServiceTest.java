
package com.tradepilot.service;

import com.tradepilot.dto.BacktestRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BacktestServiceTest {

    @Mock
    private MarketDataService marketDataService;

    private BacktestService backtestService;

    @BeforeEach
    void setUp() {
        backtestService = new BacktestService(marketDataService);
    }

    // ---------------------------------------------------------
    // 1. REQUEST VALIDATION TESTS
    // ---------------------------------------------------------

    @Test
    void shouldRejectNullRequest() {
        assertThrows(
                IllegalArgumentException.class,
                () -> backtestService.runBacktest(null)
        );
    }

    @Test
    void shouldRejectUnsupportedSymbol() {
        BacktestRequest request = createRequest();
        request.setSymbol("DOGEUSDT");

        assertThrows(
                IllegalArgumentException.class,
                () -> backtestService.runBacktest(request)
        );
    }

    @Test
    void shouldRejectInvalidRiskPercent() {
        BacktestRequest request = createRequest();
        request.setRiskPercent(3);

        assertThrows(
                IllegalArgumentException.class,
                () -> backtestService.runBacktest(request)
        );
    }

    @Test
    void shouldRejectInsufficientCandles() {

        BacktestRequest request = createRequest();

        when(marketDataService.getHistoricalCandles(
                "BTCUSDT", "5m", 100
        )).thenReturn(createFlatCandles(50));

        assertThrows(
                IllegalArgumentException.class,
                () -> backtestService.runBacktest(request)
        );
    }

    @Test
    void shouldReturnNoTradesForFlatMarket() throws Exception {

        BacktestRequest request = createRequest();

        when(marketDataService.getHistoricalCandles(
                "BTCUSDT", "5m", 100
        )).thenReturn(createFlatCandles(100));

        Map<String, Object> response =
                backtestService.runBacktest(request);

        assertEquals(0, response.get("totalTrades"));
        assertEquals(0, response.get("signalsGenerated"));
        assertEquals(1000.0, (Double) response.get("finalEquity"), 0.01);
        assertEquals(false, response.get("executionEnabled"));
    }

    // ---------------------------------------------------------
    // 2. POSITION EXECUTION TESTS
    // ---------------------------------------------------------

    @Test
    void shouldCloseLongPositionAtStopLoss() throws Exception {

        Object position = createPosition("LONG");

        Object result = processPosition(
                position,
                100, 101, 97, 99
        );

        assertEquals(true, readField(result, "closed"));
        assertEquals(0.0, (double) readField(position, "remainingQuantity"), 0.000001);
        assertEquals("STOP_LOSS", readField(position, "exitReason"));

        assertEquals(
                97.902,
                (double) readField(position, "exitPrice"),
                0.000001
        );
    }

    @Test
    void shouldCloseShortPositionAtStopLoss() throws Exception {

        Object position = createPosition("SHORT");

        Object result = processPosition(
                position,
                100, 103, 99, 102
        );

        assertEquals(true, readField(result, "closed"));
        assertEquals(0.0, (double) readField(position, "remainingQuantity"), 0.000001);
        assertEquals("STOP_LOSS", readField(position, "exitReason"));

        assertEquals(
                102.102,
                (double) readField(position, "exitPrice"),
                0.000001
        );
    }

    @Test
    void shouldCloseHalfLongPositionAtTarget1() throws Exception {

        Object position = createPosition("LONG");

        Object result = processPosition(
                position,
                100, 102, 99, 101
        );

        assertEquals(false, readField(result, "closed"));
        assertEquals(true, readField(position, "tp1Hit"));

        assertEquals(
                0.5,
                (double) readField(position, "remainingQuantity"),
                0.000001
        );

        assertEquals(
                101.898,
                (double) readField(position, "exitPrice"),
                0.000001
        );
    }

    @Test
    void shouldCloseRemainingLongPositionAtTarget2() throws Exception {

        Object position = createPosition("LONG");

        processPosition(position, 100, 102, 99, 101);

        Object result = processPosition(
                position,
                102, 103, 101, 103
        );

        assertEquals(true, readField(result, "closed"));
        assertEquals("TARGET_2", readField(position, "exitReason"));

        assertEquals(
                0.0,
                (double) readField(position, "remainingQuantity"),
                0.000001
        );

        assertEquals(
                2.3975,
                (double) readField(position, "realizedPnl"),
                0.00001
        );
    }

    @Test
    void shouldPrioritizeStopLossWhenStopAndTargetHitInSameCandle()
            throws Exception {

        Object position = createPosition("LONG");

        Object result = processPosition(
                position,
                100, 103, 97, 101
        );

        assertEquals(true, readField(result, "closed"));
        assertEquals("STOP_LOSS", readField(position, "exitReason"));
        assertEquals(false, readField(position, "tp1Hit"));
    }

    @Test
    void shouldApplySlippageToShortTargetExit() throws Exception {

        Object position = createPosition("SHORT");

        Object result = processPosition(
                position,
                100, 101, 98, 99
        );

        assertEquals(false, readField(result, "closed"));
        assertEquals(true, readField(position, "tp1Hit"));

        assertEquals(
                98.098,
                (double) readField(position, "exitPrice"),
                0.000001
        );
    }

    // ---------------------------------------------------------
    // 3. MONTHLY PERFORMANCE ANALYTICS TESTS
    // ---------------------------------------------------------

    @Test
    void shouldGroupMonthlyPerformanceUsingExitTimeInIst()
            throws Exception {

        List<Map<String, Object>> trades = new ArrayList<>();

        trades.add(createTrade(
                "LONG",
                10.0,
                "2026-02-10T10:00:00Z",
                "2026-02-12T10:00:00Z"
        ));

        trades.add(createTrade(
                "SHORT",
                -5.0,
                "2026-02-15T10:00:00Z",
                "2026-02-20T10:00:00Z"
        ));

        trades.add(createTrade(
                "LONG",
                20.0,
                "2026-03-01T10:00:00Z",
                "2026-03-05T10:00:00Z"
        ));

        Map<String, Object> analytics =
                invokeBuildPerformanceAnalytics(trades, 1000.0);

        assertEquals(
                "Asia/Kolkata",
                analytics.get("monthlyPerformanceTimezone")
        );

        List<Map<String, Object>> monthly =
                (List<Map<String, Object>>) analytics.get("monthlyPerformance");

        assertEquals(2, monthly.size());

        assertEquals("2026-02", monthly.get(0).get("month"));
        assertEquals(2, monthly.get(0).get("totalTrades"));
        assertEquals(5.0, number(monthly.get(0), "netPnl"), 0.000001);
        assertEquals(2.0, number(monthly.get(0), "profitFactor"), 0.000001);

        assertEquals("2026-03", monthly.get(1).get("month"));
        assertEquals(1, monthly.get(1).get("totalTrades"));
        assertEquals(20.0, number(monthly.get(1), "netPnl"), 0.000001);
    }

    @Test
    void shouldGroupMonthlyPerformanceByExitMonthNotEntryMonth()
            throws Exception {

        List<Map<String, Object>> trades = new ArrayList<>();

        trades.add(createTrade(
                "LONG",
                15.0,
                "2026-01-31T10:00:00Z",
                "2026-02-02T10:00:00Z"
        ));

        Map<String, Object> analytics =
                invokeBuildPerformanceAnalytics(trades, 1000.0);

        List<Map<String, Object>> monthly =
                (List<Map<String, Object>>) analytics.get("monthlyPerformance");

        assertEquals(1, monthly.size());
        assertEquals("2026-02", monthly.get(0).get("month"));
        assertEquals(15.0, number(monthly.get(0), "netPnl"), 0.000001);
    }

    // ---------------------------------------------------------
    // 4. DIRECTIONAL PERFORMANCE TESTS
    // ---------------------------------------------------------

    @Test
    void shouldCalculateLongAndShortPerformanceSeparately()
            throws Exception {

        List<Map<String, Object>> trades = new ArrayList<>();

        trades.add(createTrade(
                "LONG", 10.0,
                "2026-02-01T10:00:00Z",
                "2026-02-02T10:00:00Z"
        ));

        trades.add(createTrade(
                "LONG", -4.0,
                "2026-02-03T10:00:00Z",
                "2026-02-04T10:00:00Z"
        ));

        trades.add(createTrade(
                "SHORT", 8.0,
                "2026-02-05T10:00:00Z",
                "2026-02-06T10:00:00Z"
        ));

        Map<String, Object> analytics =
                invokeBuildPerformanceAnalytics(trades, 1000.0);

        Map<String, Object> longPerformance =
                (Map<String, Object>) analytics.get("longPerformance");

        Map<String, Object> shortPerformance =
                (Map<String, Object>) analytics.get("shortPerformance");

        assertEquals("LONG", longPerformance.get("side"));
        assertEquals(2, longPerformance.get("totalTrades"));
        assertEquals(1, longPerformance.get("winningTrades"));
        assertEquals(1, longPerformance.get("losingTrades"));
        assertEquals(6.0, number(longPerformance, "netPnl"), 0.000001);

        assertEquals("SHORT", shortPerformance.get("side"));
        assertEquals(1, shortPerformance.get("totalTrades"));
        assertEquals(1, shortPerformance.get("winningTrades"));
        assertEquals(0, shortPerformance.get("losingTrades"));
        assertEquals(8.0, number(shortPerformance, "netPnl"), 0.000001);
    }

    @Test
    void shouldHandleEmptyDirectionalPerformance()
            throws Exception {

        List<Map<String, Object>> trades = new ArrayList<>();

        trades.add(createTrade(
                "LONG",
                10.0,
                "2026-02-01T10:00:00Z",
                "2026-02-02T10:00:00Z"
        ));

        Map<String, Object> analytics =
                invokeBuildPerformanceAnalytics(trades, 1000.0);

        Map<String, Object> shortPerformance =
                (Map<String, Object>) analytics.get("shortPerformance");

        assertEquals("SHORT", shortPerformance.get("side"));
        assertEquals(0, shortPerformance.get("totalTrades"));
        assertEquals(0, shortPerformance.get("winningTrades"));
        assertEquals(0, shortPerformance.get("losingTrades"));
        assertNull(shortPerformance.get("profitFactor"));
    }

    @Test
    void shouldIgnoreTradesWithMissingExitTimestampInMonthlyAnalytics()
            throws Exception {

        List<Map<String, Object>> trades = new ArrayList<>();

        trades.add(createTrade(
                "LONG",
                10.0,
                "2026-02-01T10:00:00Z",
                "2026-02-02T10:00:00Z"
        ));

        Map<String, Object> invalidTrade = new LinkedHashMap<>();
        invalidTrade.put("side", "SHORT");
        invalidTrade.put("realizedPnl", 50.0);
        invalidTrade.put("entryTime", epoch("2026-02-03T10:00:00Z"));
        invalidTrade.put("exitTime", null);

        trades.add(invalidTrade);

        Map<String, Object> analytics =
                invokeBuildPerformanceAnalytics(trades, 1000.0);

        List<Map<String, Object>> monthly =
                (List<Map<String, Object>>) analytics.get("monthlyPerformance");

        assertEquals(1, monthly.size());
        assertEquals(1, monthly.get(0).get("totalTrades"));
        assertEquals(10.0, number(monthly.get(0), "netPnl"), 0.000001);
    }

    // ---------------------------------------------------------
    // 5. TEST HELPERS
    // ---------------------------------------------------------

    private BacktestRequest createRequest() {

        BacktestRequest request = new BacktestRequest();

        request.setSymbol("BTCUSDT");
        request.setInterval("5m");
        request.setLimit(100);
        request.setInitialCapital(1000);
        request.setRiskPercent(1);
        request.setFeePercent(0);
        request.setSlippagePercent(0.1);

        return request;
    }

    private List<List<Object>> createFlatCandles(int count) {

        List<List<Object>> candles = new ArrayList<>();

        for (int i = 0; i < count; i++) {

            List<Object> candle = new ArrayList<>();

            candle.add((long) i * 300000);
            candle.add("100");
            candle.add("100");
            candle.add("100");
            candle.add("100");
            candle.add("10");

            candles.add(candle);
        }

        return candles;
    }

    private Object createPosition(String direction) throws Exception {

        Class<?> positionClass = Class.forName(
                "com.tradepilot.service.BacktestService$Position"
        );

        Constructor<?> constructor = positionClass.getDeclaredConstructor(
                String.class,
                String.class,
                double.class,
                double.class,
                double.class,
                double.class,
                double.class,
                double.class
        );

        constructor.setAccessible(true);

        return constructor.newInstance(
                "BTCUSDT",
                direction,
                100.0,
                direction.equals("LONG") ? 98.0 : 102.0,
                direction.equals("LONG") ? 102.0 : 98.0,
                direction.equals("LONG") ? 103.0 : 97.0,
                1.0,
                2.0
        );
    }

    private Object processPosition(
            Object position,
            double open,
            double high,
            double low,
            double close
    ) throws Exception {

        Method method = BacktestService.class.getDeclaredMethod(
                "processPosition",
                position.getClass(),
                double.class,
                double.class,
                double.class,
                double.class,
                BacktestRequest.class
        );

        method.setAccessible(true);

        return method.invoke(
                backtestService,
                position,
                open,
                high,
                low,
                close,
                createRequest()
        );
    }

    private Map<String, Object> createTrade(
            String side,
            double realizedPnl,
            String entryTime,
            String exitTime
    ) {

        Map<String, Object> trade = new LinkedHashMap<>();

        trade.put("side", side);
        trade.put("realizedPnl", realizedPnl);
        trade.put("entryTime", epoch(entryTime));
        trade.put("exitTime", epoch(exitTime));

        return trade;
    }

    private long epoch(String timestamp) {
        return Instant.parse(timestamp).toEpochMilli();
    }

    private Map<String, Object> invokeBuildPerformanceAnalytics(
            List<Map<String, Object>> trades,
            double initialCapital
    ) throws Exception {

        Method method = BacktestService.class.getDeclaredMethod(
                "buildPerformanceAnalytics",
                List.class,
                double.class
        );

        method.setAccessible(true);

        return (Map<String, Object>) method.invoke(
                backtestService,
                trades,
                initialCapital
        );
    }

    private double number(Map<String, Object> map, String key) {
        return ((Number) map.get(key)).doubleValue();
    }

    private Object readField(Object object, String fieldName)
            throws Exception {

        Field field = object.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);

        return field.get(object);
    }
}
