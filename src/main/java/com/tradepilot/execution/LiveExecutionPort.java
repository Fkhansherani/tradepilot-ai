package com.tradepilot.execution;

import com.tradepilot.domain.TradingModels.*;

/** Deliberately disabled. Implement venue-specific signing, filters, order-state reconciliation,
 * protective orders and account eligibility checks before enabling any live adapter. */
public final class LiveExecutionPort implements ExecutionPort {
    @Override public PaperOrder submit(TradeSignal signal, RiskDecision risk) {
        throw new UnsupportedOperationException("LIVE TRADING IS DISABLED. Use PAPER mode.");
    }
}
