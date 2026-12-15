
package com.tradepilot.controller;

import com.tradepilot.service.PortfolioRiskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PortfolioRiskController.class)
class PortfolioRiskControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PortfolioRiskService portfolioRiskService;

    @Test
    void shouldEvaluatePortfolioRiskSuccessfully() throws Exception {

        when(portfolioRiskService.evaluatePortfolio(any()))
                .thenReturn(Map.of(
                        "riskStatus", "ACCEPTABLE",
                        "totalRisk", 100.0,
                        "riskPercent", 1.0
                ));

        String requestBody = """
                {
                    "accountBalance": 10000.0,
                    "dailyRealizedLoss": 100.0,
                    "openPositions": [
                        {
                            "symbol": "BTCUSDT",
                            "side": "LONG",
                            "entry": 90000.0,
                            "stopLoss": 89000.0,
                            "quantity": 0.01
                        }
                    ],
                    "proposedPosition": {
                        "symbol": "ETHUSDT",
                        "side": "LONG",
                        "entry": 3000.0,
                        "stopLoss": 2950.0,
                        "quantity": 0.5
                    }
                }
                """;

        mockMvc.perform(post("/api/v1/portfolio/risk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskStatus")
                        .value("ACCEPTABLE"))
                .andExpect(jsonPath("$.totalRisk").value(100.0))
                .andExpect(jsonPath("$.riskPercent").value(1.0));

        verify(portfolioRiskService).evaluatePortfolio(any());
    }

    @Test
    void shouldReturnBadRequestWhenRiskEvaluationFails() throws Exception {

        when(portfolioRiskService.evaluatePortfolio(any()))
                .thenThrow(new IllegalArgumentException(
                        "Account balance must be positive"
                ));

        String requestBody = """
                {
                    "accountBalance": -1000.0,
                    "dailyRealizedLoss": 0.0,
                    "openPositions": [],
                    "proposedPosition": {
                        "symbol": "BTCUSDT",
                        "side": "LONG",
                        "entry": 90000.0,
                        "stopLoss": 89000.0,
                        "quantity": 0.01
                    }
                }
                """;

        mockMvc.perform(post("/api/v1/portfolio/risk")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error")
                        .value("Account balance must be positive"));

        verify(portfolioRiskService).evaluatePortfolio(any());
    }
}
