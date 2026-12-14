package com.tradepilot.service;

import com.tradepilot.domain.TradingModels.*;
import com.tradepilot.engine.RiskEngine;
import com.tradepilot.engine.StrategyEngine;
import com.tradepilot.execution.PaperExecutionAdapter;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TradingService {
    private final StrategyEngine strategy;
    private final RiskEngine risk;
    private final PaperExecutionAdapter paper;
    private final Map<String, PaperOrder> orders = new ConcurrentHashMap<>();
    public TradingService(StrategyEngine strategy, RiskEngine risk, PaperExecutionAdapter paper) {
        this.strategy = strategy; this.risk = risk; this.paper = paper;
    }
    public Map<String, Object> analyzeAndPaperTrade(AnalysisRequest request) {
        TradeSignal signal = strategy.analyze(request);
        // Prototype values only. Replace with reconciled broker/account equity and daily PnL.
        RiskDecision decision = risk.evaluate(signal, request.accountEquity(), BigDecimal.ZERO,
                (int) orders.values().stream().filter(o -> o.status() == OrderStatus.ACCEPTED).count(), true);
        PaperOrder order = null;
        if (decision.approved()) {
            order = paper.submit(signal, decision);
            orders.put(order.orderId(), order);
        }
        return Map.of("signal", signal, "risk", decision, "paperOrder", order == null ? "NOT_PLACED" : order);
    }
    public Map<String, PaperOrder> orders() { return Map.copyOf(orders); }
}
