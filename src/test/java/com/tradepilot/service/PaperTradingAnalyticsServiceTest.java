
package com.tradepilot.service;

import com.tradepilot.entity.PaperTrade;
import com.tradepilot.repository.PaperTradeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaperTradingAnalyticsServiceTest {

    private PaperTradeRepository repository;
    private PaperTradingAnalyticsService service;

    @BeforeEach
    void setUp() {
        repository = mock(PaperTradeRepository.class);
        service = new PaperTradingAnalyticsService(repository);
    }

    private PaperTrade createTrade(
            long id,
            double pnl,
            String symbol) {

        PaperTrade trade = new PaperTrade();

        trade.setId(id);
        trade.setSymbol(symbol);
        trade.setSide("LONG");
        trade.setEntry(100.0);
        trade.setExitPrice(100.0 + pnl);
        trade.setPnl(pnl);
        trade.setCloseReason("TARGET_1");
        trade.setStatus("CLOSED");

        return trade;
    }

    @Test
    void shouldReturnZeroAnalyticsWhenNoClosedTradesExist() {

        when(repository.findByStatusOrderByIdAsc("CLOSED"))
                .thenReturn(List.of());

        Map<String, Object> result =
                service.getPerformanceAnalytics();

        assertEquals(0, result.get("totalTrades"));
        assertEquals(0, result.get("winningTrades"));
        assertEquals(0, result.get("losingTrades"));
        assertEquals(0.0, result.get("winRatePercent"));
        assertEquals(0.0, result.get("totalRealizedPnl"));
        assertEquals(0.0, result.get("maximumDrawdown"));
        assertEquals(false, result.get("executionEnabled"));

        verify(repository).findByStatusOrderByIdAsc("CLOSED");
    }

    @Test
    void shouldCalculateTradingPerformanceCorrectly() {

        List<PaperTrade> trades = List.of(
                createTrade(1, 10.0, "BTCUSDT"),
                createTrade(2, -4.0, "ETHUSDT"),
                createTrade(3, 6.0, "BTCUSDT"),
                createTrade(4, -8.0, "ETHUSDT")
        );

        when(repository.findByStatusOrderByIdAsc("CLOSED"))
                .thenReturn(trades);

        Map<String, Object> result =
                service.getPerformanceAnalytics();

        assertEquals(4, result.get("totalTrades"));
        assertEquals(2, result.get("winningTrades"));
        assertEquals(2, result.get("losingTrades"));
        assertEquals(0, result.get("breakevenTrades"));

        assertEquals(50.0, result.get("winRatePercent"));
        assertEquals(4.0, result.get("totalRealizedPnl"));

        assertEquals(16.0, result.get("grossProfit"));
        assertEquals(12.0, result.get("grossLoss"));

        assertEquals(8.0, result.get("averageProfit"));
        assertEquals(-6.0, result.get("averageLoss"));

        assertEquals(1.33, result.get("profitFactor"));
        assertEquals("CALCULATED", result.get("profitFactorStatus"));

        assertEquals(8.0, result.get("maximumDrawdown"));

        assertEquals("ANALYSIS_ONLY", result.get("mode"));
        assertEquals(false, result.get("executionEnabled"));

        assertEquals(4, ((List<?>) result.get("trades")).size());
    }

    @Test
    void shouldHandleProfitFactorWhenThereAreNoLosingTrades() {

        List<PaperTrade> trades = List.of(
                createTrade(1, 10.0, "BTCUSDT"),
                createTrade(2, 5.0, "ETHUSDT")
        );

        when(repository.findByStatusOrderByIdAsc("CLOSED"))
                .thenReturn(trades);

        Map<String, Object> result =
                service.getPerformanceAnalytics();

        assertEquals(100.0, result.get("winRatePercent"));
        assertNull(result.get("profitFactor"));
        assertEquals("NO_LOSSES", result.get("profitFactorStatus"));
    }
}
