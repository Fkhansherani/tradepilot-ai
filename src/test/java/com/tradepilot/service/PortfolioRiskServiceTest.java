
package com.tradepilot.service;

import com.tradepilot.dto.PortfolioRiskRequest;
import com.tradepilot.dto.PortfolioRiskRequest.Position;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioRiskServiceTest {

    private final PortfolioRiskService service =
            new PortfolioRiskService();

    private Position position(
            String symbol,
            String side,
            double entry,
            double stopLoss,
            double quantity) {

        return new Position(
                symbol, side, entry, stopLoss, quantity
        );
    }

    private List<?> errors(Map<String, Object> result) {
        return (List<?>) result.get("errors");
    }

    @Test
    void shouldApprovePortfolioWithinLimits() {

        PortfolioRiskRequest request = new PortfolioRiskRequest(
                1000,
                0,
                List.of(
                        position("BTCUSDT", "LONG", 100, 90, 0.1)
                ),
                position("ETHUSDT", "SHORT", 100, 110, 0.1)
        );

        Map<String, Object> result =
                service.evaluatePortfolio(request);

        assertEquals("PORTFOLIO_APPROVED", result.get("decision"));
        assertEquals(2.0, result.get("totalOpenRisk"));
        assertEquals(20.0, result.get("totalNotionalExposure"));
        assertEquals(false, result.get("executionEnabled"));
    }

    @Test
    void shouldRejectDuplicateSymbol() {

        PortfolioRiskRequest request = new PortfolioRiskRequest(
                1000,
                0,
                List.of(
                        position("BTCUSDT", "LONG", 100, 90, 0.1)
                ),
                position("BTCUSDT", "SHORT", 100, 110, 0.1)
        );

        Map<String, Object> result =
                service.evaluatePortfolio(request);

        assertEquals("PORTFOLIO_REJECTED", result.get("decision"));

        assertTrue(errors(result).stream().anyMatch(
                error -> error.toString().contains("Duplicate symbol")
        ));
    }

    @Test
    void shouldRejectMoreThanThreePositions() {

        PortfolioRiskRequest request = new PortfolioRiskRequest(
                1000,
                0,
                List.of(
                        position("BTCUSDT", "LONG", 100, 99, 0.1),
                        position("ETHUSDT", "LONG", 100, 99, 0.1),
                        position("BNBUSDT", "LONG", 100, 99, 0.1)
                ),
                position("XRPUSDT", "SHORT", 100, 101, 0.1)
        );

        Map<String, Object> result =
                service.evaluatePortfolio(request);

        assertEquals("PORTFOLIO_REJECTED", result.get("decision"));

        assertTrue(errors(result).stream().anyMatch(
                error -> error.toString().contains("Maximum open position")
        ));
    }

    @Test
    void shouldRejectExposureAboveAccountBalance() {

        PortfolioRiskRequest request = new PortfolioRiskRequest(
                1000,
                0,
                List.of(
                        position("BTCUSDT", "LONG", 1000, 999, 1)
                ),
                position("ETHUSDT", "SHORT", 1000, 1001, 0.1)
        );

        Map<String, Object> result =
                service.evaluatePortfolio(request);

        assertEquals("PORTFOLIO_REJECTED", result.get("decision"));

        assertTrue(errors(result).stream().anyMatch(
                error -> error.toString().contains("notional exposure")
        ));
    }

    @Test
    void shouldBlockWhenDailyLossLimitIsReached() {

        PortfolioRiskRequest request = new PortfolioRiskRequest(
                1000,
                30,
                List.of(),
                position("ETHUSDT", "SHORT", 100, 101, 0.1)
        );

        Map<String, Object> result =
                service.evaluatePortfolio(request);

        assertEquals("PORTFOLIO_REJECTED", result.get("decision"));

        assertTrue(errors(result).stream().anyMatch(
                error -> error.toString().contains("Daily loss limit")
        ));
    }

    @Test
    void shouldRejectWhenDailyLossBudgetWouldBeExceeded() {

        PortfolioRiskRequest request = new PortfolioRiskRequest(
                1000,
                29,
                List.of(),
                position("XRPUSDT", "LONG", 100, 95, 1)
        );

        Map<String, Object> result =
                service.evaluatePortfolio(request);

        assertEquals("PORTFOLIO_REJECTED", result.get("decision"));

        assertTrue(errors(result).stream().anyMatch(
                error -> error.toString().contains(
                        "Daily loss budget would be exceeded"
                )
        ));
    }

    @Test
    void shouldApproveWhenDailyLossBudgetIsAvailable() {

        PortfolioRiskRequest request = new PortfolioRiskRequest(
                1000,
                20,
                List.of(),
                position("XRPUSDT", "LONG", 100, 95, 1)
        );

        Map<String, Object> result =
                service.evaluatePortfolio(request);

        assertEquals("PORTFOLIO_APPROVED", result.get("decision"));
        assertTrue(errors(result).isEmpty());
        assertEquals(false, result.get("executionEnabled"));
    }

    @Test
    void shouldRejectWhenPortfolioRiskExceedsThreePercent() {

        PortfolioRiskRequest request = new PortfolioRiskRequest(
                1000,
                0,
                List.of(),
                position("XRPUSDT", "LONG", 100, 95, 7)
        );

        Map<String, Object> result =
                service.evaluatePortfolio(request);

        assertEquals("PORTFOLIO_REJECTED", result.get("decision"));

        assertTrue(errors(result).stream().anyMatch(
                error -> error.toString().contains(
                        "Total portfolio risk exceeds"
                )
        ));
    }

    @Test
    void shouldRejectInvalidLongStopLoss() {

        PortfolioRiskRequest request = new PortfolioRiskRequest(
                1000,
                0,
                List.of(),
                position("ETHUSDT", "LONG", 100, 105, 0.1)
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> service.evaluatePortfolio(request)
        );
    }
}
