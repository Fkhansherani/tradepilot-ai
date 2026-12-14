
package com.tradepilot.service;

import com.tradepilot.entity.PaperTrade;
import com.tradepilot.repository.PaperTradeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PaperTradingLearningServiceTest {

    private PaperTradeRepository repository;
    private PaperTradingLearningService service;

    @BeforeEach
    void setUp() {
        repository = mock(PaperTradeRepository.class);
        service = new PaperTradingLearningService(repository);
    }

    private PaperTrade createTrade(
            long id,
            String symbol,
            String side,
            String closeReason,
            double pnl) {

        PaperTrade trade = new PaperTrade();

        trade.setId(id);
        trade.setSymbol(symbol);
        trade.setSide(side);
        trade.setCloseReason(closeReason);
        trade.setPnl(pnl);
        trade.setStatus("CLOSED");

        return trade;
    }

    @Test
    void shouldReportInsufficientDataWhenThereAreNoTrades() {

        when(repository.findByStatusOrderByIdAsc("CLOSED"))
                .thenReturn(List.of());

        Map<String, Object> result =
                service.evaluateHistoricalPerformance();

        assertEquals(0, result.get("totalTradesEvaluated"));
        assertEquals(0.0, result.get("winRatePercent"));
        assertEquals(0.0, result.get("totalRealizedPnl"));

        assertEquals(
                "INSUFFICIENT_DATA",
                result.get("evaluationStatus")
        );

        assertEquals(false, result.get("executionEnabled"));
        assertEquals(false, result.get("strategyModificationEnabled"));
    }

    @Test
    void shouldEvaluateSymbolSideAndCloseReasonGroups() {

        List<PaperTrade> trades = List.of(
                createTrade(1, "BTCUSDT", "LONG", "TARGET_1", 10.0),
                createTrade(2, "BTCUSDT", "LONG", "STOP_LOSS", -4.0),
                createTrade(3, "ETHUSDT", "SHORT", "TARGET_2", 6.0),
                createTrade(4, "ETHUSDT", "SHORT", "STOP_LOSS", -2.0)
        );

        when(repository.findByStatusOrderByIdAsc("CLOSED"))
                .thenReturn(trades);

        Map<String, Object> result =
                service.evaluateHistoricalPerformance();

        assertEquals(4, result.get("totalTradesEvaluated"));
        assertEquals(2, result.get("winningTrades"));
        assertEquals(2, result.get("losingTrades"));
        assertEquals(50.0, result.get("winRatePercent"));
        assertEquals(10.0, result.get("totalRealizedPnl"));

        Map<?, ?> symbolGroups =
                (Map<?, ?>) result.get("performanceBySymbolAndSide");

        assertTrue(symbolGroups.containsKey("BTCUSDT_LONG"));
        assertTrue(symbolGroups.containsKey("ETHUSDT_SHORT"));

        Map<?, ?> closeReasonGroups =
                (Map<?, ?>) result.get("performanceByCloseReason");

        assertTrue(closeReasonGroups.containsKey("TARGET_1"));
        assertTrue(closeReasonGroups.containsKey("STOP_LOSS"));

        assertEquals(
                "INSUFFICIENT_DATA",
                result.get("evaluationStatus")
        );
    }

    @Test
    void shouldHandleBreakevenTrades() {

        List<PaperTrade> trades = List.of(
                createTrade(1, "BTCUSDT", "LONG", "TARGET_1", 0.0)
        );

        when(repository.findByStatusOrderByIdAsc("CLOSED"))
                .thenReturn(trades);

        Map<String, Object> result =
                service.evaluateHistoricalPerformance();

        assertEquals(1, result.get("totalTradesEvaluated"));
        assertEquals(0, result.get("winningTrades"));
        assertEquals(0, result.get("losingTrades"));
        assertEquals(1, result.get("breakevenTrades"));
        assertEquals(0.0, result.get("totalRealizedPnl"));
    }
}
