package com.tradepilot.execution;

import com.tradepilot.domain.TradingModels.*;

public interface ExecutionPort {
    PaperOrder submit(TradeSignal signal, RiskDecision risk);
}
