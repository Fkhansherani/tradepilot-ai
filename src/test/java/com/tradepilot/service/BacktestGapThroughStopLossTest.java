
package com.tradepilot.service;

import com.tradepilot.dto.BacktestRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class BacktestGapThroughStopLossTest {

    private BacktestService service;

    @BeforeEach
    void setUp() {
        service = new BacktestService(
                mock(MarketDataService.class)
        );
    }

    @Test
    void shouldExecuteLongStopLossAtGapDownOpeningPrice()
            throws Exception {

        Object position = createPosition("LONG");

        Object result = processPosition(
                position,
                95.0,
                96.0,
                94.0,
                95.5
        );

        double expectedExitPrice = 95.0 * 0.999;

        assertEquals(
                true,
                readField(result, "closed")
        );

        assertEquals(
                "STOP_LOSS",
                readField(position, "exitReason")
        );

        assertEquals(
                expectedExitPrice,
                (double) readField(position, "exitPrice"),
                0.000001
        );

        assertTrue(
                (double) readField(position, "exitPrice") < 98.0,
                "LONG gap-down exit should be below stop-loss"
        );
    }

    @Test
    void shouldExecuteShortStopLossAtGapUpOpeningPrice()
            throws Exception {

        Object position = createPosition("SHORT");

        Object result = processPosition(
                position,
                105.0,
                106.0,
                104.0,
                105.5
        );

        double expectedExitPrice = 105.0 * 1.001;

        assertEquals(
                true,
                readField(result, "closed")
        );

        assertEquals(
                "STOP_LOSS",
                readField(position, "exitReason")
        );

        assertEquals(
                expectedExitPrice,
                (double) readField(position, "exitPrice"),
                0.000001
        );

        assertTrue(
                (double) readField(position, "exitPrice") > 102.0,
                "SHORT gap-up exit should be above stop-loss"
        );
    }

    private Object createPosition(String direction)
            throws Exception {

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

        BacktestRequest request = new BacktestRequest();

        request.setSymbol("BTCUSDT");
        request.setInterval("5m");
        request.setLimit(100);
        request.setInitialCapital(1000);
        request.setRiskPercent(1);
        request.setFeePercent(0);
        request.setSlippagePercent(0.1);

        return method.invoke(
                service,
                position,
                open,
                high,
                low,
                close,
                request
        );
    }

    private Object readField(
            Object object,
            String fieldName
    ) throws Exception {

        Field field = object.getClass()
                .getDeclaredField(fieldName);

        field.setAccessible(true);

        return field.get(object);
    }
}
