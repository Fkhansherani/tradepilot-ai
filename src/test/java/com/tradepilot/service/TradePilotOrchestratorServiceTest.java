
package com.tradepilot.service;

import com.tradepilot.dto.OrchestratorRequest;
import com.tradepilot.dto.PortfolioRiskRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TradePilotOrchestratorServiceTest {

    @Mock
    private MarketDataValidationService validationService;

    @Mock
    private MarketScannerService scannerService;

    @Mock
    private MarketRegimeService regimeService;

    @Mock
    private RiskManagementService riskManagementService;

    @Mock
    private PortfolioRiskService portfolioRiskService;

    @InjectMocks
    private TradePilotOrchestratorService orchestratorService;

    @Test
    void shouldBlockWhenMarketDataIsInvalid() {

        when(validationService.validateMarketData(
                anyString(), anyString(), anyInt()
        )).thenReturn(Map.of("valid", false));

        OrchestratorRequest request = new OrchestratorRequest(
                1000, 1, 0, List.of(), "5m", 100
        );

        Map<String, Object> response =
                orchestratorService.analyze(request);

        assertEquals(
                "BLOCKED_INVALID_MARKET_DATA",
                response.get("status")
        );

        assertEquals("NO_TRADE", response.get("decision"));

        verifyNoInteractions(scannerService);
        verifyNoInteractions(regimeService);
        verifyNoInteractions(riskManagementService);
        verifyNoInteractions(portfolioRiskService);
    }

    @Test
    void shouldCompleteAnalysisAndApprovePortfolioCandidate() {

        when(validationService.validateMarketData(
                anyString(), anyString(), anyInt()
        )).thenReturn(Map.of("valid", true));

        when(scannerService.scanMarket(anyString(), anyInt()))
                .thenReturn(Map.of("mode", "ANALYSIS_ONLY"));

        when(regimeService.scanRegimes(anyString(), anyInt()))
                .thenReturn(Map.of("mode", "ANALYSIS_ONLY"));

        Map<String, Object> riskCandidate = Map.of(
                "symbol", "BTCUSDT",
                "signal", "LONG",
                "riskDecision", "RISK_APPROVED",
                "entry", 50000.0,
                "stopLoss", 49500.0,
                "target1", 51000.0,
                "target2", 51500.0,
                "positionQuantity", 0.001
        );

        when(riskManagementService.evaluateRisk(
                anyDouble(), anyDouble(), anyString(), anyInt()
        )).thenReturn(Map.of(
                "results", List.of(riskCandidate)
        ));

        when(portfolioRiskService.evaluatePortfolio(
                any(PortfolioRiskRequest.class)
        )).thenReturn(Map.of(
                "decision", "PORTFOLIO_APPROVED"
        ));

        OrchestratorRequest request = new OrchestratorRequest(
                1000, 1, 0, List.of(), "5m", 100
        );

        Map<String, Object> response =
                orchestratorService.analyze(request);

        assertEquals(
                "ANALYSIS_COMPLETED",
                response.get("status")
        );

        assertEquals(
                "PAPER_CANDIDATE_APPROVED",
                response.get("decision")
        );

        assertEquals(false, response.get("orderCreated"));
        assertEquals(false, response.get("liveTradingEnabled"));

        verify(portfolioRiskService, times(1))
                .evaluatePortfolio(any(PortfolioRiskRequest.class));
    }

    @Test
    void shouldRejectInvalidRiskPercent() {

        OrchestratorRequest request = new OrchestratorRequest(
                1000, 5, 0, List.of(), "5m", 100
        );

        assertThrows(
                IllegalArgumentException.class,
                () -> orchestratorService.analyze(request)
        );

        verifyNoInteractions(validationService);
    }

    @Test
    void shouldNotRunPortfolioCheckForRejectedCandidate() {

        when(validationService.validateMarketData(
                anyString(), anyString(), anyInt()
        )).thenReturn(Map.of("valid", true));

        when(scannerService.scanMarket(anyString(), anyInt()))
                .thenReturn(Map.of());

        when(regimeService.scanRegimes(anyString(), anyInt()))
                .thenReturn(Map.of());

        Map<String, Object> rejectedCandidate = Map.of(
                "symbol", "BTCUSDT",
                "signal", "LONG",
                "riskDecision", "RISK_REJECTED",
                "reason", "Risk limit exceeded"
        );

        when(riskManagementService.evaluateRisk(
                anyDouble(), anyDouble(), anyString(), anyInt()
        )).thenReturn(Map.of(
                "results", List.of(rejectedCandidate)
        ));

        OrchestratorRequest request = new OrchestratorRequest(
                1000, 1, 0, List.of(), "5m", 100
        );

        Map<String, Object> response =
                orchestratorService.analyze(request);

        assertEquals(
                "NO_APPROVED_CANDIDATE",
                response.get("decision")
        );

        verifyNoInteractions(portfolioRiskService);
    }
}
