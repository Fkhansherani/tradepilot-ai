
package com.tradepilot.service;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.mockito.Mockito.*;

class PositionMonitorServiceTest {

    @Test
    void shouldMonitorOpenPositionUsingBinancePrice() {

        PaperTradingService paperTradingService =
                mock(PaperTradingService.class);

        MarketDataService marketDataService =
                mock(MarketDataService.class);

        PositionMonitorService monitor =
                new PositionMonitorService(
                        paperTradingService,
                        marketDataService
                );

        Map<String, Object> position = Map.of(
                "orderId", 1L,
                "symbol", "BTCUSDT"
        );

        when(paperTradingService.getOpenPositions())
                .thenReturn(List.of(position));

        when(marketDataService.getPrice("BTCUSDT"))
                .thenReturn(Map.of(
                        "symbol", "BTCUSDT",
                        "price", "90500",
                        "source", "BINANCE_USDT_FUTURES"
                ));

        when(paperTradingService.monitorPosition(1L, 90500.0))
                .thenReturn(Map.of(
                        "status", "PAPER_ORDER_CLOSED",
                        "closeReason", "TARGET_1"
                ));

        monitor.monitorOpenPositions();

        verify(marketDataService, times(1))
                .getPrice("BTCUSDT");

        verify(paperTradingService, times(1))
                .monitorPosition(1L, 90500.0);
    }

    @Test
    void shouldNotFetchPriceWhenNoPositionsAreOpen() {

        PaperTradingService paperTradingService =
                mock(PaperTradingService.class);

        MarketDataService marketDataService =
                mock(MarketDataService.class);

        PositionMonitorService monitor =
                new PositionMonitorService(
                        paperTradingService,
                        marketDataService
                );

        when(paperTradingService.getOpenPositions())
                .thenReturn(List.of());

        monitor.monitorOpenPositions();

        verifyNoInteractions(marketDataService);
    }
}
