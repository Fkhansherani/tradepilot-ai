package com.tradepilot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.math.BigDecimal;

@ConfigurationProperties(prefix = "tradepilot.risk")
public record RiskProperties(BigDecimal riskPerTrade, BigDecimal maxDailyLoss,
                             int maxOpenPositions, BigDecimal maxNotionalEquityFraction,
                             BigDecimal maxLeverage, BigDecimal maxSlippageBps,
                             BigDecimal minRiskReward) {}
