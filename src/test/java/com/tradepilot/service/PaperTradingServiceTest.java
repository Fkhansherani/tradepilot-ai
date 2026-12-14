
package com.tradepilot.service;

import com.tradepilot.dto.PaperOrderRequest;
import com.tradepilot.entity.PaperTrade;
import com.tradepilot.repository.PaperTradeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PaperTradingServiceTest {

    private PaperTradeRepository repository;
    private PaperTradingService service;

    @BeforeEach
    void setUp() {

        repository = mock(PaperTradeRepository.class);

        PortfolioRiskService riskService =
                new PortfolioRiskService();

        service = new PaperTradingService(
                repository,
                riskService
        );

        when(repository.findByStatusOrderByIdAsc("OPEN"))
                .thenReturn(List.of());

        when(repository.findByStatusOrderByIdAsc("CLOSED"))
                .thenReturn(List.of());

        when(repository.save(any(PaperTrade.class)))
                .thenAnswer(invocation -> {
                    PaperTrade trade = invocation.getArgument(0);

                    if (trade.getId() == null) {
                        trade.setId(1L);
                    }

                    return trade;
                });
    }

    private PaperOrderRequest longOrder() {
        return new PaperOrderRequest(
                "BTCUSDT", "LONG",
                100, 95, 105, 110, 1, false
        );
    }

    private PaperOrderRequest shortOrder() {
        return new PaperOrderRequest(
                "ETHUSDT", "SHORT",
                100, 105, 95, 90, 1, false
        );
    }

    @Test
    void shouldCreatePaperOrderAfterBackendRiskApproval() {

        Map<String, Object> result =
                service.createOrder(longOrder());

        assertEquals("PAPER_ORDER_OPEN", result.get("status"));
        assertEquals("BTCUSDT", result.get("symbol"));
        assertEquals("PORTFOLIO_APPROVED", result.get("riskDecision"));
        assertEquals(1000.0, result.get("virtualAccountBalance"));
        assertEquals(false, result.get("executionEnabled"));
        assertEquals(1L, result.get("orderId"));

        verify(repository).save(any(PaperTrade.class));
    }

    @Test
    void shouldRejectOrderExceedingAccountExposure() {

        PaperOrderRequest oversizedOrder =
                new PaperOrderRequest(
                        "BTCUSDT", "LONG",
                        100, 95, 105, 110, 11, false
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createOrder(oversizedOrder)
        );

        verify(repository, never()).save(any(PaperTrade.class));
    }

    @Test
    void shouldKeepPositionOpenWhenNoTargetIsReached() {

        PaperTrade trade = createTrade(longOrder());

        when(repository.findById(1L))
                .thenReturn(Optional.of(trade));

        Map<String, Object> result =
                service.monitorPosition(1L, 102);

        assertEquals("PAPER_ORDER_OPEN", result.get("status"));
        assertEquals(2.0, result.get("unrealizedPnl"));

        verify(repository, never()).save(any(PaperTrade.class));
    }

    @Test
    void shouldCloseLongPositionAtTarget() {

        PaperTrade trade = createTrade(longOrder());

        when(repository.findById(1L))
                .thenReturn(Optional.of(trade));

        Map<String, Object> result =
                service.monitorPosition(1L, 106);

        assertEquals("PAPER_ORDER_CLOSED", result.get("status"));
        assertEquals("TARGET_1", result.get("closeReason"));
        assertEquals(6.0, result.get("realizedPnl"));

        assertEquals("CLOSED", trade.getStatus());
        assertEquals(106.0, trade.getExitPrice());
        assertEquals(6.0, trade.getPnl());

        verify(repository).save(trade);
    }

    @Test
    void shouldCloseLongPositionAtStopLoss() {

        PaperTrade trade = createTrade(longOrder());

        when(repository.findById(1L))
                .thenReturn(Optional.of(trade));

        Map<String, Object> result =
                service.monitorPosition(1L, 94);

        assertEquals("PAPER_ORDER_CLOSED", result.get("status"));
        assertEquals("STOP_LOSS", result.get("closeReason"));
        assertEquals(-6.0, result.get("realizedPnl"));

        verify(repository).save(trade);
    }

    @Test
    void shouldCalculateShortPositionProfit() {

        PaperTrade trade = createTrade(shortOrder());

        when(repository.findById(1L))
                .thenReturn(Optional.of(trade));

        Map<String, Object> result =
                service.monitorPosition(1L, 94);

        assertEquals("PAPER_ORDER_CLOSED", result.get("status"));
        assertEquals("TARGET_1", result.get("closeReason"));
        assertEquals(6.0, result.get("realizedPnl"));
    }

    @Test
    void shouldRejectLiveExecutionRequest() {

        PaperOrderRequest invalidOrder =
                new PaperOrderRequest(
                        "BTCUSDT", "LONG",
                        100, 95, 105, 110, 1, true
                );

        assertThrows(
                IllegalArgumentException.class,
                () -> service.createOrder(invalidOrder)
        );

        verify(repository, never()).save(any(PaperTrade.class));
    }

    private PaperTrade createTrade(PaperOrderRequest request) {

        PaperTrade trade = new PaperTrade();

        trade.setId(1L);
        trade.setSymbol(request.symbol());
        trade.setSide(request.signal());
        trade.setEntry(request.entry());
        trade.setStopLoss(request.stopLoss());
        trade.setTarget1(request.target1());
        trade.setTarget2(request.target2());
        trade.setQuantity(request.positionQuantity());
        trade.setStatus("OPEN");
        trade.setMode("PAPER_TRADING");
        trade.setExecutionEnabled(false);

        return trade;
    }
}
