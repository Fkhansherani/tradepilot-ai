package com.tradepilot.engine;

import com.tradepilot.domain.TradingModels.Candle;
import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;

public final class IndicatorEngine {
    private static final MathContext MC = MathContext.DECIMAL64;
    private IndicatorEngine() {}

    public static BigDecimal ema(List<Candle> candles, int period) {
        if (candles.size() < period) throw new IllegalArgumentException("Not enough candles for EMA" + period);
        BigDecimal alpha = BigDecimal.valueOf(2.0 / (period + 1.0));
        BigDecimal value = candles.get(0).close();
        for (int i = 1; i < candles.size(); i++) {
            value = candles.get(i).close().multiply(alpha, MC)
                    .add(value.multiply(BigDecimal.ONE.subtract(alpha), MC), MC);
        }
        return value;
    }

    public static BigDecimal rsi(List<Candle> candles, int period) {
        if (candles.size() <= period) throw new IllegalArgumentException("Not enough candles for RSI" + period);
        BigDecimal gains = BigDecimal.ZERO, losses = BigDecimal.ZERO;
        for (int i = candles.size() - period; i < candles.size(); i++) {
            BigDecimal delta = candles.get(i).close().subtract(candles.get(i - 1).close());
            if (delta.signum() > 0) gains = gains.add(delta);
            else losses = losses.add(delta.abs());
        }
        if (losses.signum() == 0) return BigDecimal.valueOf(100);
        BigDecimal rs = gains.divide(losses, MC);
        return BigDecimal.valueOf(100).subtract(BigDecimal.valueOf(100)
                .divide(BigDecimal.ONE.add(rs), MC), MC);
    }
}
