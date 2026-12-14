package com.tradepilot.execution;

import com.tradepilot.domain.TradingModels.*;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.UUID;

@Component
public class PaperExecutionAdapter implements ExecutionPort {
    @Override public PaperOrder submit(TradeSignal s, RiskDecision r) {
        if (!r.approved()) throw new IllegalArgumentException("Risk decision rejected: " + r.reason());
        return new PaperOrder("PAPER-" + UUID.randomUUID(), s.symbol(), s.side(), r.quantity(),
                s.entry(), s.stopLoss(), s.takeProfit(), OrderStatus.ACCEPTED, "PAPER", Instant.now());
    }
}
