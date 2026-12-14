
package com.tradepilot.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RiskManagementServiceTest {

    @Mock
    private StrategyService strategyService;

    @InjectMocks
    private RiskManagementService riskManagementService;

    private Map<String, Object> createStrategy(
            String symbol,
            String signal,
            double entry,
            double stopLoss,
            double target1,
            double target2) {

        return Map.of(
                "symbol", symbol,
                "signal", signal,
                "entry", entry,
                "stopLoss", stopLoss,
                "target1", target1,
                "target2", target2
        );
    }

    private void mockStrategies(Map<String, Object> strategy) {
        when(strategyService.analyzeStrategies("5m", 100))
                .thenReturn(Map.of("results", List.of(strategy)));
    }

    @Test
    void shouldApproveValidShortPosition() {

        Map<String, Object> strategy = createStrategy(
                "ETHUSDT", "SHORT",
                100, 105, 95, 90
        );

        mockStrategies(strategy);

        Map<String, Object> response =
                riskManagementService.evaluateRisk(
                        1000, 1, "5m", 100
                );

        List<?> results = (List<?>) response.get("results");

        Map<?, ?> result = (Map<?, ?>) results.get(0);

        assertEquals("RISK_APPROVED", result.get("riskDecision"));
        assertEquals(10.0, result.get("riskAmount"));
        assertEquals(10.0, result.get("estimatedLossAtStop"));
        assertEquals(2.0, result.get("target2RiskReward"));
        assertEquals(false, result.get("executionEnabled"));
    }

    @Test
    void shouldReturnNotApplicableForNoTrade() {

        Map<String, Object> strategy = Map.of(
                "symbol", "BTCUSDT",
                "signal", "NO_TRADE"
        );

        mockStrategies(strategy);

        Map<String, Object> response =
                riskManagementService.evaluateRisk(
                        1000, 1, "5m", 100
                );

        List<?> results = (List<?>) response.get("results");

        Map<?, ?> result = (Map<?, ?>) results.get(0);

        assertEquals("NOT_APPLICABLE", result.get("riskDecision"));
        assertEquals(0, result.get("positionQuantity"));
        assertEquals(false, result.get("executionEnabled"));
    }

    @Test
    void shouldRejectInvalidAccountBalance() {

        assertThrows(
                IllegalArgumentException.class,
                () -> riskManagementService.evaluateRisk(
                        0, 1, "5m", 100
                )
        );
    }

    @Test
    void shouldRejectRiskPercentAboveTwo() {

        assertThrows(
                IllegalArgumentException.class,
                () -> riskManagementService.evaluateRisk(
                        1000, 2.5, "5m", 100
                )
        );
    }

    @Test
    void shouldRejectInvalidPriceStructure() {

        Map<String, Object> strategy = createStrategy(
                "ETHUSDT", "LONG",
                100, 105, 110, 120
        );

        mockStrategies(strategy);

        Map<String, Object> response =
                riskManagementService.evaluateRisk(
                        1000, 1, "5m", 100
                );

        List<?> results = (List<?>) response.get("results");

        Map<?, ?> result = (Map<?, ?>) results.get(0);

        assertEquals("RISK_REJECTED", result.get("riskDecision"));
        assertEquals(0, result.get("positionQuantity"));
    }

    @Test
    void shouldRejectLowTargetTwoRiskReward() {

        Map<String, Object> strategy = createStrategy(
                "ETHUSDT", "SHORT",
                100, 105, 99, 98.5
        );

        mockStrategies(strategy);

        Map<String, Object> response =
                riskManagementService.evaluateRisk(
                        1000, 1, "5m", 100
                );

        List<?> results = (List<?>) response.get("results");

        Map<?, ?> result = (Map<?, ?>) results.get(0);

        assertEquals("RISK_REJECTED", result.get("riskDecision"));
        assertTrue(
                result.get("reason").toString()
                        .contains("Target 2 risk/reward")
        );
    }
}
