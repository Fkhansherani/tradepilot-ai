package com.tradepilot.engine;

import com.tradepilot.config.RiskProperties;
import com.tradepilot.domain.TradingModels.*;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;
import java.math.MathContext;

@Component
public class RiskEngine {
    private static final MathContext MC = MathContext.DECIMAL64;
    private final RiskProperties p;
    public RiskEngine(RiskProperties p) { this.p = p; }

    public RiskDecision evaluate(TradeSignal s, BigDecimal equity, BigDecimal realizedDailyPnl,
                                 int openPositions, boolean marketDataFresh) {
        if (s.side() == Side.FLAT) return reject("No trade signal");
        if (!marketDataFresh) return reject("Market data stale");
        if (equity == null || equity.signum() <= 0) return reject("Invalid account equity");
        if (openPositions >= p.maxOpenPositions()) return reject("Maximum open positions reached");
        if (realizedDailyPnl != null && realizedDailyPnl.compareTo(equity.multiply(p.maxDailyLoss()).negate()) <= 0)
            return reject("Daily loss limit reached");
        BigDecimal distance = s.entry().subtract(s.stopLoss()).abs();
        if (distance.signum() <= 0) return reject("Invalid stop distance");
        BigDecimal reward = s.takeProfit().subtract(s.entry()).abs();
        BigDecimal rr = reward.divide(distance, MC);
        if (rr.compareTo(p.minRiskReward()) < 0) return reject("Risk/reward below minimum");
        BigDecimal riskAmount = equity.multiply(p.riskPerTrade(), MC);
        BigDecimal qty = riskAmount.divide(distance, MC);
        BigDecimal notional = qty.multiply(s.entry(), MC);
        BigDecimal maxNotional = equity.multiply(p.maxNotionalEquityFraction(), MC)
                .multiply(p.maxLeverage(), MC);
        if (notional.compareTo(maxNotional) > 0) {
            qty = maxNotional.divide(s.entry(), MC);
            notional = qty.multiply(s.entry(), MC);
            riskAmount = qty.multiply(distance, MC);
        }
        if (qty.signum() <= 0) return reject("Calculated quantity is zero");
        return new RiskDecision(true, "Approved by deterministic risk rules", qty, riskAmount, notional);
    }
    private RiskDecision reject(String reason) {
        return new RiskDecision(false, reason, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
