package com.tradepilot.engine;

import com.tradepilot.config.RiskProperties;
import com.tradepilot.domain.TradingModels.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class RiskEngineTest {
    private final RiskEngine engine = new RiskEngine(new RiskProperties(
            new BigDecimal("0.0025"), new BigDecimal("0.01"), 1,
            new BigDecimal("0.20"), BigDecimal.ONE, new BigDecimal("10"), new BigDecimal("2.0")));
    @Test void rejectsFlatSignal() {
        var s = new TradeSignal("BTCUSDT", AssetClass.CRYPTO_FUTURES, Style.INTRADAY, Side.FLAT,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "none", Instant.now());
        assertFalse(engine.evaluate(s, new BigDecimal("10000"), BigDecimal.ZERO, 0, true).approved());
    }
    @Test void approvesValidLongWithinLimits() {
        var s = new TradeSignal("BTCUSDT", AssetClass.CRYPTO_FUTURES, Style.INTRADAY, Side.LONG,
                new BigDecimal("100"), new BigDecimal("99"), new BigDecimal("102"), new BigDecimal("0.7"), "test", Instant.now());
        var d = engine.evaluate(s, new BigDecimal("10000"), BigDecimal.ZERO, 0, true);
        assertTrue(d.approved());
        assertEquals(0, new BigDecimal("20").compareTo(d.quantity()));
    }
}
