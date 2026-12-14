
package com.tradepilot.service;

import com.tradepilot.dto.BacktestRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

class BacktestMarkToMarketTest {

    private BacktestService backtestService;

    @BeforeEach
    void setUp() {
        backtestService = new BacktestService(null);
    }

    @Test
    void shouldCalculateLongUnrealizedPnlAfterExitSlippage()
            throws Exception {

        Object position = createPosition("LONG");
        BacktestRequest request = createRequest(0, 0.1);

        double pnl = calculateUnrealizedPnl(
                position, 105.0, request
        );

        assertEquals(4.895, pnl, 0.000001);
    }

    @Test
    void shouldCalculateShortUnrealizedPnlAfterExitSlippage()
            throws Exception {

        Object position = createPosition("SHORT");
        BacktestRequest request = createRequest(0, 0.1);

        double pnl = calculateUnrealizedPnl(
                position, 95.0, request
        );

        assertEquals(4.905, pnl, 0.000001);
    }

    @Test
    void shouldDeductRemainingEntryAndEstimatedExitFees()
            throws Exception {

        Object position = createPosition("LONG");
        BacktestRequest request = createRequest(0.1, 0.1);

        double pnl = calculateUnrealizedPnl(
                position, 105.0, request
        );

        assertEquals(4.690105, pnl, 0.000001);
    }

    @Test
    void shouldCalculateUnrealizedPnlOnlyForRemainingQuantityAfterTp1()
            throws Exception {

        Object position = createPosition("LONG");

        Field quantityField =
                position.getClass().getDeclaredField("remainingQuantity");

        quantityField.setAccessible(true);
        quantityField.setDouble(position, 0.5);

        BacktestRequest request = createRequest(0, 0.1);

        double pnl = calculateUnrealizedPnl(
                position, 105.0, request
        );

        assertEquals(2.4475, pnl, 0.000001);
    }

    @Test
    void shouldReturnZeroUnrealizedPnlForClosedPosition()
            throws Exception {

        Object position = createPosition("LONG");

        Field closedField =
                position.getClass().getDeclaredField("closed");

        closedField.setAccessible(true);
        closedField.setBoolean(position, true);

        BacktestRequest request = createRequest(0, 0.1);

        double pnl = calculateUnrealizedPnl(
                position, 105.0, request
        );

        assertEquals(0.0, pnl, 0.000001);
    }

    private Object createPosition(String direction) throws Exception {

        Class<?> positionClass = Class.forName(
                "com.tradepilot.service.BacktestService$Position"
        );

        Constructor<?> constructor =
                positionClass.getDeclaredConstructor(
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

    private BacktestRequest createRequest(
            double feePercent,
            double slippagePercent) {

        BacktestRequest request = new BacktestRequest();

        request.setSymbol("BTCUSDT");
        request.setInterval("5m");
        request.setLimit(100);
        request.setInitialCapital(1000);
        request.setRiskPercent(1);
        request.setFeePercent(feePercent);
        request.setSlippagePercent(slippagePercent);

        return request;
    }

    private double calculateUnrealizedPnl(
            Object position,
            double closePrice,
            BacktestRequest request) throws Exception {

        Method method = BacktestService.class.getDeclaredMethod(
                "calculateUnrealizedPnl",
                position.getClass(),
                double.class,
                BacktestRequest.class
        );

        method.setAccessible(true);

        return (double) method.invoke(
                backtestService,
                position,
                closePrice,
                request
        );
    }
}
