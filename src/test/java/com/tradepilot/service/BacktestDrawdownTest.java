package com.tradepilot.service;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BacktestDrawdownTest {

    private Object createTracker(double initialEquity) throws Exception {
        Class<?> trackerClass = Class.forName(
                "com.tradepilot.service.BacktestService$DrawdownTracker"
        );

        Constructor<?> constructor =
                trackerClass.getDeclaredConstructor(double.class);

        constructor.setAccessible(true);

        return constructor.newInstance(initialEquity);
    }

    private void update(Object tracker, double equity) throws Exception {
        Method method = tracker.getClass().getDeclaredMethod(
                "update",
                double.class
        );

        method.setAccessible(true);
        method.invoke(tracker, equity);
    }

    private double getField(Object tracker, String fieldName)
            throws Exception {

        Field field = tracker.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);

        return field.getDouble(tracker);
    }

    @Test
    void shouldCalculateMaximumDrawdown() throws Exception {

        Object tracker = createTracker(1000);

        update(tracker, 1100);
        update(tracker, 1050);
        update(tracker, 900);

        assertEquals(1100, getField(tracker, "peakEquity"), 0.000001);
        assertEquals(200, getField(tracker, "maximumDrawdown"), 0.000001);
    }

    @Test
    void shouldCalculateMaximumDrawdownPercentage() throws Exception {

        Object tracker = createTracker(1000);

        update(tracker, 1200);
        update(tracker, 900);

        assertEquals(
                25.0,
                getField(tracker, "maximumDrawdownPercent"),
                0.000001
        );
    }

    @Test
    void shouldUpdatePeakEquityWhenNewHighIsReached() throws Exception {

        Object tracker = createTracker(1000);

        update(tracker, 1100);
        update(tracker, 1200);
        update(tracker, 1150);

        assertEquals(1200, getField(tracker, "peakEquity"), 0.000001);
        assertEquals(50, getField(tracker, "maximumDrawdown"), 0.000001);
    }

    @Test
    void shouldIgnoreNonFiniteEquityValues() throws Exception {

        Object tracker = createTracker(1000);

        update(tracker, 900);
        update(tracker, Double.NaN);
        update(tracker, Double.POSITIVE_INFINITY);
        update(tracker, Double.NEGATIVE_INFINITY);

        assertEquals(1000, getField(tracker, "peakEquity"), 0.000001);
        assertEquals(100, getField(tracker, "maximumDrawdown"), 0.000001);
        assertEquals(
                10.0,
                getField(tracker, "maximumDrawdownPercent"),
                0.000001
        );
    }

    @Test
    void shouldHandleZeroInitialEquityWithoutInvalidPercentage()
            throws Exception {

        Object tracker = createTracker(0);

        update(tracker, -100);

        assertEquals(0, getField(tracker, "peakEquity"), 0.000001);
        assertEquals(100, getField(tracker, "maximumDrawdown"), 0.000001);
        assertEquals(
                0,
                getField(tracker, "maximumDrawdownPercent"),
                0.000001
        );
    }
}