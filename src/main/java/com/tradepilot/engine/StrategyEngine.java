package com.tradepilot.engine;

import com.tradepilot.domain.TradingModels.*;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.math.MathContext;
import java.time.Instant;
import java.util.List;

@Component
public class StrategyEngine {
    private static final MathContext MC = MathContext.DECIMAL64;

    public TradeSignal analyze(AnalysisRequest request) {
        List<Candle> candles = request.candles();
        int min = request.style() == Style.SCALP ? 55 : 60;
        if (candles.size() < min) return flat(request, "Insufficient candle history");
        BigDecimal ema20 = IndicatorEngine.ema(candles, 20);
        BigDecimal ema50 = IndicatorEngine.ema(candles, 50);
        BigDecimal rsi = IndicatorEngine.rsi(candles, 14);
        BigDecimal close = candles.get(candles.size() - 1).close();
        boolean bullish = ema20.compareTo(ema50) > 0 && close.compareTo(ema20) > 0
                && rsi.compareTo(BigDecimal.valueOf(52)) >= 0 && rsi.compareTo(BigDecimal.valueOf(70)) < 0;
        boolean bearish = ema20.compareTo(ema50) < 0 && close.compareTo(ema20) < 0
                && rsi.compareTo(BigDecimal.valueOf(30)) > 0 && rsi.compareTo(BigDecimal.valueOf(48)) <= 0;
        if (!bullish && !bearish) return flat(request, "No aligned EMA/RSI setup; wait");

        BigDecimal atrProxy = averageRange(candles, 14);
        BigDecimal stopDistance = atrProxy.multiply(new BigDecimal("1.5"), MC);
        if (stopDistance.signum() <= 0) return flat(request, "Invalid volatility estimate");
        Side side = bullish ? Side.LONG : Side.SHORT;
        BigDecimal stop = bullish ? close.subtract(stopDistance) : close.add(stopDistance);
        BigDecimal targetDistance = stopDistance.multiply(new BigDecimal("2.0"), MC);
        BigDecimal target = bullish ? close.add(targetDistance) : close.subtract(targetDistance);
        return new TradeSignal(request.symbol(), request.assetClass(), request.style(), side,
                close, stop, target, new BigDecimal("0.55"),
                "Rule-based prototype: EMA20/EMA50 trend + RSI confirmation. Not a validated edge.", Instant.now());
    }

    private BigDecimal averageRange(List<Candle> candles, int period) {
        BigDecimal total = BigDecimal.ZERO;
        for (int i = candles.size() - period; i < candles.size(); i++)
            total = total.add(candles.get(i).high().subtract(candles.get(i).low()).abs());
        return total.divide(BigDecimal.valueOf(period), MC);
    }

    private TradeSignal flat(AnalysisRequest r, String why) {
        return new TradeSignal(r.symbol(), r.assetClass(), r.style(), Side.FLAT,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, why, Instant.now());
    }
}
