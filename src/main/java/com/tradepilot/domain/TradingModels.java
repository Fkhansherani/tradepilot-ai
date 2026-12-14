package com.tradepilot.domain;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public final class TradingModels {
    private TradingModels() {}
    public enum AssetClass { CRYPTO_FUTURES, US_EQUITY }
    public enum Venue { BINANCE, BITGET, STOCK_BROKER, PAPER }
    public enum Side { LONG, SHORT, FLAT }
    public enum Style { SCALP, INTRADAY, SWING }
    public enum OrderStatus { ACCEPTED, FILLED, REJECTED, CLOSED }

    public record Candle(Instant time, BigDecimal open, BigDecimal high, BigDecimal low,
                         BigDecimal close, BigDecimal volume) {}

    public record AnalysisRequest(@NotBlank String symbol, @NotNull AssetClass assetClass,
                                  @NotNull Style style, @NotNull BigDecimal accountEquity,
                                  @NotEmpty List<Candle> candles) {}

    public record TradeSignal(String symbol, AssetClass assetClass, Style style, Side side,
                              BigDecimal entry, BigDecimal stopLoss, BigDecimal takeProfit,
                              BigDecimal confidence, String rationale, Instant createdAt) {}

    public record RiskDecision(boolean approved, String reason, BigDecimal quantity,
                               BigDecimal riskAmount, BigDecimal notional) {}

    public record PaperOrder(String orderId, String symbol, Side side, BigDecimal quantity,
                             BigDecimal entry, BigDecimal stopLoss, BigDecimal takeProfit,
                             OrderStatus status, String mode, Instant createdAt) {}
}
